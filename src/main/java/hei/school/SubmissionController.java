package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SubmissionController {

    private static final Logger LOGGER = LoggerFactory.getLogger(SubmissionController.class);
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int TIME_USED_DECIMALS = 1;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private SmsSender smsSender;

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
            LocalDateTime endsAt = startedAt.plusMinutes(durationMinutes);
            if (submittedAt.isAfter(endsAt)) {
                return ResponseEntity.status(422).body(Map.of(
                        "error", "Le temps imparti est écoulé : la soumission est refusée.",
                        "startedAt", startedAt,
                        "endsAt", endsAt,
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
        List<Map<String, Object>> submissionRows = jdbcTemplate.queryForList(
                "SELECT s.*, e.title, e.deadline, e.max_points, e.duration_minutes, es.started_at "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = s.exercise_id AND es.student_id = s.student_id "
                        + "WHERE s.id = ?",
                id);
        if (submissionRows.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        Map<String, Object> submissionRow = submissionRows.get(0);
        java.sql.Date deadlineDate = (java.sql.Date) submissionRow.get("deadline");
        LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
        LocalDateTime submittedAt = ((Timestamp) submissionRow.get("submitted_at")).toLocalDateTime();

        Integer durationMinutes = null;
        LocalDateTime startedAt = null;
        Long timeUsedSeconds = null;
        BigDecimal timeUsedMinutes = null;
        if (submissionRow.get("duration_minutes") != null) {
            durationMinutes = ((Number) submissionRow.get("duration_minutes")).intValue();
            Timestamp startedTimestamp = (Timestamp) submissionRow.get("started_at");
            if (startedTimestamp != null) {
                startedAt = startedTimestamp.toLocalDateTime();
                timeUsedSeconds = Math.max(0L, Duration.between(startedAt, submittedAt).getSeconds());
                timeUsedMinutes = BigDecimal.valueOf(timeUsedSeconds)
                        .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP);
            }
        }
        Double rawPoints = null;
        Double grade = null;
        String feedback = null;
        if (submissionRow.get("raw_points") != null) {
            BigDecimal rawPointsValue = (BigDecimal) submissionRow.get("raw_points");
            BigDecimal maxPoints = (BigDecimal) submissionRow.get("max_points");
            rawPoints = rawPointsValue.doubleValue();
            grade = GradeCalculator.gradeOutOf20(rawPointsValue, maxPoints, deadline, submittedAt).doubleValue();
            feedback = (String) submissionRow.get("feedback");
        }
        return ResponseEntity.ok(new SubmissionDetail(
                ((Number) submissionRow.get("id")).longValue(),
                (String) submissionRow.get("title"),
                ((Number) submissionRow.get("student_id")).longValue(),
                (String) submissionRow.get("content"),
                (String) submissionRow.get("repo_url"),
                submittedAt,
                durationMinutes,
                startedAt,
                timeUsedSeconds,
                timeUsedMinutes,
                GradeCalculator.isLate(deadline, submittedAt),
                GradeCalculator.lateDays(deadline, submittedAt),
                rawPoints,
                grade,
                feedback));
    }

    @PutMapping("/submissions/{id}/grade")
    public ResponseEntity<?> grade(@PathVariable long id, @RequestBody Map<String, Object> body) {
        Optional<ResponseEntity<?>> requestError = validateGradeRequest(body);
        if (requestError.isPresent()) {
            return requestError.get();
        }
        double points = ((Number) body.get("points")).doubleValue();
        String feedback = (String) body.get("feedback");

        Optional<Map<String, Object>> submission = findSubmissionForGrade(id);
        if (submission.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of("error", "Soumission introuvable"));
        }
        Map<String, Object> submissionRow = submission.get();
        double maxPointsValue = ((BigDecimal) submissionRow.get("max_points")).doubleValue();
        Optional<ResponseEntity<?>> pointsError = validatePoints(points, maxPointsValue);
        if (pointsError.isPresent()) {
            return pointsError.get();
        }

        GradeBreakdown breakdown = calculateGrade(submissionRow, points);
        BigDecimal grade = breakdown.grade();
        long lateDays = breakdown.lateDays();
        boolean late = breakdown.late();

        persistGrade(id, points, feedback);
        boolean smsSent = notifyStudent(submissionRow, grade, late, lateDays, feedback);
        return ResponseEntity.ok(gradeResponse(id, points, maxPointsValue, grade, late, lateDays, feedback, smsSent));
    }

    private GradeResult gradeResponse(long submissionId, double points, double maxPoints,
                                      BigDecimal grade, boolean late, long lateDays,
                                      String feedback, boolean smsSent) {
        return new GradeResult(submissionId, points, maxPoints, grade.doubleValue(),
                late, lateDays, feedback, smsSent);
    }

    private boolean notifyStudent(Map<String, Object> submissionRow, BigDecimal grade,
                                  boolean late, long lateDays, String feedback) {
        // notify the student by email
        String fullName = (String) submissionRow.get("full_name");
        String firstName = fullName.split(" ")[0];
        String title = (String) submissionRow.get("title");
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("notes@kilasy.test");
        message.setTo((String) submissionRow.get("email"));
        message.setSubject("Kilasy : nouvelle note pour " + title);
        String text = "Bonjour " + firstName + ",\n\n"
                + "Ta note pour « " + title + " » est disponible : " + grade + "/20.\n";
        if (late) {
            text += "\nUne pénalité de retard de "
                    + GradeCalculator.penaltyRate(lateDays).movePointRight(2).stripTrailingZeros().toPlainString()
                    + " % a été appliquée (" + lateDays + " jour(s) de retard).\n";
        }
        if (feedback != null && !feedback.isBlank()) {
            text += "\nCommentaire de l'enseignant : " + feedback + "\n";
        }
        text += "\nL'équipe Kilasy";
        message.setText(text);
        // Email is a notification only: an unavailable mail server must never
        // make the already stored grade fail to be returned.
        try {
            mailSender.send(message);
            LOGGER.info("Email de note envoyé à {}", submissionRow.get("email"));
        } catch (RuntimeException ex) {
            LOGGER.warn("Échec de l'envoi de l'email de note à {}", submissionRow.get("email"), ex);
        }

        // The SMS is a notification only: if the provider fails, the grade is
        // already stored and must stay published. The failure is logged and
        // does not bubble up to the caller.
        boolean smsSent = false;
        String phone = (String) submissionRow.get("phone");
        if (phone != null && !phone.isBlank()) {
            String smsText = "Votre note pour « " + title + " » est disponible : "
                    + grade.toPlainString().replace('.', ',') + "/20.";
            try {
                smsSender.send(phone, smsText);
                smsSent = true;
            } catch (RuntimeException ex) {
                LOGGER.warn("Échec de l'envoi du SMS à {} pour « {} »", phone, title, ex);
            }
        } else {
            LOGGER.info("Aucun numéro enregistré pour {}", submissionRow.get("email"));
        }
        return smsSent;
    }

    private void persistGrade(long submissionId, double points, String feedback) {
        jdbcTemplate.update("UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?",
                points, feedback, submissionId);
    }

    private GradeBreakdown calculateGrade(Map<String, Object> submissionRow, double points) {
        java.sql.Date deadlineDate = (java.sql.Date) submissionRow.get("deadline");
        LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
        LocalDateTime submittedAt = ((Timestamp) submissionRow.get("submitted_at")).toLocalDateTime();
        long lateDays = GradeCalculator.lateDays(deadline, submittedAt);
        boolean late = lateDays > 0;
        BigDecimal rawPoints = BigDecimal.valueOf(points);
        BigDecimal maxPoints = (BigDecimal) submissionRow.get("max_points");
        BigDecimal grade = GradeCalculator.gradeOutOf20(rawPoints, maxPoints, deadline, submittedAt);
        return new GradeBreakdown(grade, lateDays, late);
    }

    private record GradeBreakdown(BigDecimal grade, long lateDays, boolean late) {
    }

    private Optional<ResponseEntity<?>> validateGradeRequest(Map<String, Object> body) {
        if (body.get("points") == null) {
            return Optional.of(ResponseEntity.badRequest().body(Map.of("error", "points est obligatoire")));
        }
        return Optional.empty();
    }

    private Optional<ResponseEntity<?>> validatePoints(double points, double maxPointsValue) {
        if (points < 0 || points > maxPointsValue) {
            return Optional.of(ResponseEntity.badRequest()
                    .body(Map.of("error", "Les points doivent être entre 0 et " + maxPointsValue)));
        }
        return Optional.empty();
    }

    private Optional<Map<String, Object>> findSubmissionForGrade(long submissionId) {
        List<Map<String, Object>> submissionRows = jdbcTemplate.queryForList(
                "SELECT s.*, e.title, e.deadline, e.max_points, st.full_name, st.email, st.phone "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id JOIN student st ON st.id = s.student_id "
                        + "WHERE s.id = ?",
                submissionId);
        return submissionRows.stream().findFirst();
    }
}
