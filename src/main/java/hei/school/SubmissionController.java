package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubmissionController {

    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int TIME_USED_DECIMALS = 1;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private GradingService gradingService;

    @Autowired
    private SubmissionDetailsQuery submissionDetails;

    @PostMapping("/exercises/{id}/submissions")
    public ResponseEntity<?> submit(@PathVariable long id, @RequestBody Map<String, Object> body) {
        if (body.get("studentId") == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "studentId est obligatoire"));
        }
        long studentId = ((Number) body.get("studentId")).longValue();
        String content = (String) body.get("content");
        String repoUrl = (String) body.get("repoUrl");
        if ((content == null || content.isBlank()) && (repoUrl == null || repoUrl.isBlank())) {
            return ResponseEntity.badRequest().body(Map.of("error", "Il faut du code ou un lien vers un dépôt GitHub"));
        }
        if (repoUrl != null && !repoUrl.isBlank() && !repoUrl.startsWith("https://github.com/")) {
            return ResponseEntity.badRequest().body(Map.of("error", "Le lien doit pointer vers GitHub"));
        }

        List<Map<String, Object>> exerciseRows = jdbcTemplate.queryForList("SELECT * FROM exercise WHERE id = ?", id);
        if (exerciseRows.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Exercice introuvable"));
        }
        List<Map<String, Object>> studentRows = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (studentRows.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Étudiant introuvable"));
        }
        Integer existingSubmissionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM submission WHERE exercise_id = ? AND student_id = ?", Integer.class, id, studentId);
        if (existingSubmissionCount != null && existingSubmissionCount > 0) {
            return ResponseEntity.status(409).body(Map.of("error", "Cet étudiant a déjà soumis cet exercice"));
        }

        Map<String, Object> exercise = exerciseRows.get(0);
        java.sql.Date deadlineDate = (java.sql.Date) exercise.get("deadline");
        LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
        Integer durationMinutes = exercise.get("duration_minutes") == null ? null
                : ((Number) exercise.get("duration_minutes")).intValue();
        LocalDateTime submittedAt = LocalDateTime.now();

        LocalDateTime startedAt = null;
        if (durationMinutes != null) {
            List<Map<String, Object>> startRows = jdbcTemplate.queryForList(
                    "SELECT started_at FROM exercise_start WHERE exercise_id = ? AND student_id = ?",
                    id, studentId);
            if (startRows.isEmpty()) {
                return ResponseEntity.status(422).body(Map.of(
                        "error", "Vous devez d'abord ouvrir l'exercice pour démarrer le décompte.",
                        "exerciseId", id,
                        "studentId", studentId));
            }
            startedAt = ((Timestamp) startRows.get(0).get("started_at")).toLocalDateTime();
            TimeLimit timeLimit = new TimeLimit(startedAt, durationMinutes);
            if (timeLimit.isLate(submittedAt)) {
                return ResponseEntity.status(422).body(Map.of(
                        "error", "Le temps imparti est écoulé : la soumission est refusée.",
                        "startedAt", startedAt,
                        "endsAt", timeLimit.endsAt(),
                        "durationMinutes", durationMinutes));
            }
        }

        boolean late = GradeCalculator.isLate(deadline, submittedAt);

        jdbcTemplate.update(
                "INSERT INTO submission (exercise_id, student_id, content, repo_url, submitted_at) VALUES (?, ?, ?, ?, ?)",
                id, studentId, content, repoUrl, Timestamp.valueOf(submittedAt));
        Long submissionId = jdbcTemplate.queryForObject("SELECT max(id) FROM submission", Long.class);

        Long timeUsedSeconds = null;
        BigDecimal timeUsedMinutes = null;
        if (durationMinutes != null && startedAt != null) {
            timeUsedSeconds = Math.max(0L, Duration.between(startedAt, submittedAt).getSeconds());
            timeUsedMinutes = BigDecimal.valueOf(timeUsedSeconds)
                    .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP);
        }
        String message = late ? "Soumission enregistrée, mais en retard" : "Soumission enregistrée";
        return ResponseEntity.status(201).body(new SubmissionAccepted(
                submissionId, submittedAt, late, durationMinutes, timeUsedSeconds, timeUsedMinutes, message));
    }

    @GetMapping("/submissions/{id}")
    public ResponseEntity<?> get(@PathVariable long id) {
        Optional<SubmissionView> found = submissionDetails.findDetailsById(id);
        if (found.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        SubmissionView view = found.get();
        LocalDate deadline = view.deadline();
        LocalDateTime submittedAt = view.submittedAt();
        LocalDateTime startedAt = view.startedAt();
        Long timeUsedSeconds = null;
        BigDecimal timeUsedMinutes = null;
        if (view.durationMinutes() != null && startedAt != null) {
            timeUsedSeconds = Math.max(0L, Duration.between(startedAt, submittedAt).getSeconds());
            timeUsedMinutes = BigDecimal.valueOf(timeUsedSeconds)
                    .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP);
        }
        Double rawPoints = null;
        Double grade = null;
        if (view.rawPoints() != null) {
            rawPoints = view.rawPoints().doubleValue();
            grade = GradeCalculator.gradeOutOf20(
                    view.rawPoints(), view.maxPoints(), deadline, submittedAt).doubleValue();
        }
        return ResponseEntity.ok(new SubmissionDetail(
                view.id(),
                view.title(),
                view.studentId(),
                view.content(),
                view.repoUrl(),
                submittedAt,
                view.durationMinutes(),
                startedAt,
                timeUsedSeconds,
                timeUsedMinutes,
                GradeCalculator.isLate(deadline, submittedAt),
                GradeCalculator.lateDays(deadline, submittedAt),
                rawPoints,
                grade,
                view.feedback()));
    }

    @PutMapping("/submissions/{id}/grade")
    public ResponseEntity<?> grade(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Optional<ResponseEntity<?>> requestError = validateGradeRequest(body);
        if (requestError.isPresent()) {
            return requestError.get();
        }
        double points = ((Number) body.get("points")).doubleValue();
        String feedback = (String) body.get("feedback");
        try {
            return ResponseEntity.ok(gradingService.grade(id, points, feedback));
        } catch (SubmissionNotFoundException ex) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        } catch (InvalidPointsException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Les points doivent être entre 0 et " + ex.maxPoints()));
        }
    }

    private Optional<ResponseEntity<?>> validateGradeRequest(Map<String, Object> body) {
        if (body.get("points") == null) {
            return Optional.of(ResponseEntity.badRequest().body(Map.of("error", "points est obligatoire")));
        }
        return Optional.empty();
    }
}
