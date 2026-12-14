package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Grade transcript of a student.
 */
@Component
public class GradeReport {

    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int TIME_USED_DECIMALS = 1;
    private static final int AVERAGE_DECIMALS = 2;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Transcript> build(long studentId) {
        List<Map<String, Object>> studentRows = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (studentRows.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> studentRow = studentRows.get(0);

        List<Map<String, Object>> exerciseRows = jdbcTemplate.queryForList(
                "SELECT e.title, e.deadline, e.max_points, e.duration_minutes, s.id AS submission_id, "
                        + "s.submitted_at, s.raw_points, s.feedback, es.started_at "
                        + "FROM exercise e LEFT JOIN submission s ON s.exercise_id = e.id AND s.student_id = ? "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = e.id AND es.student_id = ? "
                        + "ORDER BY e.deadline",
                studentId, studentId);

        List<TranscriptLine> exerciseLines = new ArrayList<>();
        BigDecimal totalGrades = BigDecimal.ZERO;
        int gradedCount = 0;
        for (Map<String, Object> exerciseRow : exerciseRows) {
            Date deadlineDate = (Date) exerciseRow.get("deadline");
            LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
            String title = (String) exerciseRow.get("title");

            Integer durationMinutes = exerciseRow.get("duration_minutes") == null ? null
                    : ((Number) exerciseRow.get("duration_minutes")).intValue();
            Timestamp startedTimestamp = (Timestamp) exerciseRow.get("started_at");
            LocalDateTime startedAt = startedTimestamp == null ? null : startedTimestamp.toLocalDateTime();

            LocalDateTime submittedAt = null;
            Long timeUsedSeconds = null;
            BigDecimal timeUsedMinutes = null;
            Boolean late = null;
            Long lateDays = null;
            String status;
            BigDecimal grade = null;
            String feedback = null;

            if (exerciseRow.get("submission_id") == null) {
                status = deadline != null && deadline.isBefore(LocalDate.now()) ? "NON RENDU" : "À RENDRE";
            } else {
                submittedAt = ((Timestamp) exerciseRow.get("submitted_at")).toLocalDateTime();
                if (durationMinutes != null && startedAt != null) {
                    timeUsedSeconds = Math.max(0L, Duration.between(startedAt, submittedAt).getSeconds());
                    timeUsedMinutes = BigDecimal.valueOf(timeUsedSeconds)
                            .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP);
                }
                late = GradeCalculator.isLate(deadline, submittedAt);
                lateDays = GradeCalculator.lateDays(deadline, submittedAt);
                if (exerciseRow.get("raw_points") == null) {
                    status = "EN ATTENTE DE CORRECTION";
                } else {
                    BigDecimal rawPoints = (BigDecimal) exerciseRow.get("raw_points");
                    BigDecimal maxPoints = (BigDecimal) exerciseRow.get("max_points");
                    grade = GradeCalculator.gradeOutOf20(rawPoints, maxPoints, deadline, submittedAt);
                    status = "CORRIGÉ";
                    feedback = (String) exerciseRow.get("feedback");
                    totalGrades = totalGrades.add(grade);
                    gradedCount++;
                }
            }

            exerciseLines.add(new TranscriptLine(title, deadline, durationMinutes, startedAt,
                    submittedAt, timeUsedSeconds, timeUsedMinutes, late, lateDays, status, grade, feedback));
        }

        BigDecimal average = gradedCount == 0 ? null
                : totalGrades.divide(new BigDecimal(gradedCount), AVERAGE_DECIMALS, RoundingMode.HALF_UP);
        return Optional.of(new Transcript(
                (String) studentRow.get("reference"),
                (String) studentRow.get("full_name"),
                (String) studentRow.get("email"),
                (String) studentRow.get("cohort"),
                exerciseLines,
                average));
    }
}
