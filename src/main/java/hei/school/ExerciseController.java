package hei.school;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ExerciseController {

    private static final double DEFAULT_MAX_POINTS = 20;
    private static final long DEFAULT_TEACHER_ID = 1L;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/exercises")
    public List<Exercise> list() {
        return jdbcTemplate.query("SELECT * FROM exercise ORDER BY deadline",
                (resultSet, rowNumber) -> mapExercise(resultSet));
    }

    @GetMapping("/exercises/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        List<Exercise> found = jdbcTemplate.query(
                "SELECT * FROM exercise WHERE id = ?", (resultSet, rowNumber) -> mapExercise(resultSet), id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        return ResponseEntity.ok(found.get(0));
    }

    @PostMapping("/exercises")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String title = (String) body.get("title");
        if (title == null || title.trim().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le titre est obligatoire"));
        }

        LocalDate deadline = null;
        if (body.get("deadline") != null) {
            try {
                deadline = LocalDate.parse((String) body.get("deadline"));
            } catch (Exception ex) {
                return ResponseEntity.badRequest().body(Map.of("error", "L'échéance doit être au format AAAA-MM-JJ"));
            }
            if (deadline.isBefore(LocalDate.now())) {
                return ResponseEntity.badRequest().body(Map.of("error", "L'échéance doit être dans le futur"));
            }
        }

        Integer durationMinutes = null;
        if (body.get("durationMinutes") != null) {
            durationMinutes = ((Number) body.get("durationMinutes")).intValue();
            if (durationMinutes <= 0) {
                return ResponseEntity.badRequest().body(Map.of("error", "La durée doit être positive"));
            }
        }

        if (deadline == null && durationMinutes == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Il faut une échéance ou une durée"));
        }

        double maxPoints = DEFAULT_MAX_POINTS;
        if (body.get("maxPoints") != null) {
            maxPoints = ((Number) body.get("maxPoints")).doubleValue();
        }
        if (maxPoints <= 0) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le barème doit être positif"));
        }
        // TODO: get the logged-in teacher once authentication exists
        long teacherId = DEFAULT_TEACHER_ID;
        if (body.get("teacherId") != null) {
            teacherId = ((Number) body.get("teacherId")).longValue();
        }

        jdbcTemplate.update(
                "INSERT INTO exercise (teacher_id, title, description, max_points, deadline, duration_minutes) VALUES (?, ?, ?, ?, ?, ?)",
                teacherId, title, body.get("description"), maxPoints,
                deadline == null ? null : Date.valueOf(deadline), durationMinutes);
        Long id = jdbcTemplate.queryForObject("SELECT max(id) FROM exercise", Long.class);

        Map<String, Object> result = new HashMap<>();
        result.put("id", id);
        result.put("title", title);
        result.put("maxPoints", maxPoints);
        result.put("deadline", deadline);
        result.put("durationMinutes", durationMinutes);
        System.out.println("Nouvel exercice créé : " + title + " (id " + id + ")");
        return ResponseEntity.status(201).body(result);
    }

    @PostMapping("/exercises/{id}/start")
    public ResponseEntity<?> start(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null || body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();

        List<Exercise> found = jdbcTemplate.query(
                "SELECT * FROM exercise WHERE id = ?", (resultSet, rowNumber) -> mapExercise(resultSet), id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        Exercise exercise = found.get(0);
        if (exercise.getDurationMinutes() == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Cet exercice n'est pas minuté"));
        }

        Integer studentCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM student WHERE id = ?", Integer.class, studentId);
        if (studentCount == null || studentCount == 0) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }
        Integer submissionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM submission WHERE exercise_id = ? AND student_id = ?",
                Integer.class, id, studentId);
        if (submissionCount != null && submissionCount > 0) {
            return ResponseEntity.status(409).body(Map.of("error", "Cet étudiant a déjà soumis cet exercice"));
        }

        // Opening the exercise twice does not restart the countdown.
        int insertedRows = jdbcTemplate.update(
                "INSERT INTO exercise_start (exercise_id, student_id, started_at) VALUES (?, ?, ?) "
                        + "ON CONFLICT (exercise_id, student_id) DO NOTHING",
                id, studentId, Timestamp.valueOf(LocalDateTime.now()));

        Map<String, Object> startRow = jdbcTemplate.queryForMap(
                "SELECT started_at FROM exercise_start WHERE exercise_id = ? AND student_id = ?",
                id, studentId);
        LocalDateTime startedAt = ((Timestamp) startRow.get("started_at")).toLocalDateTime();
        LocalDateTime endsAt = startedAt.plusMinutes(exercise.getDurationMinutes());
        long remainingSeconds = Math.max(0L, Duration.between(LocalDateTime.now(), endsAt).getSeconds());

        Map<String, Object> result = new HashMap<>();
        result.put("exerciseId", id);
        result.put("studentId", studentId);
        result.put("durationMinutes", exercise.getDurationMinutes());
        result.put("startedAt", startedAt);
        result.put("endsAt", endsAt);
        result.put("remainingSeconds", remainingSeconds);
        result.put("alreadyStarted", insertedRows == 0);
        return ResponseEntity.status(insertedRows == 0 ? 200 : 201).body(result);
    }

    private Exercise mapExercise(ResultSet resultSet) throws SQLException {
        Exercise exercise = new Exercise();
        exercise.setId(resultSet.getLong("id"));
        exercise.setTeacherId(resultSet.getLong("teacher_id"));
        exercise.setTitle(resultSet.getString("title"));
        exercise.setDescription(resultSet.getString("description"));
        exercise.setMaxPoints(resultSet.getDouble("max_points"));
        Date deadline = resultSet.getDate("deadline");
        exercise.setDeadline(deadline == null ? null : deadline.toLocalDate());
        int durationMinutes = resultSet.getInt("duration_minutes");
        exercise.setDurationMinutes(resultSet.wasNull() ? null : durationMinutes);
        return exercise;
    }
}
