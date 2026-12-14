package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Map<String, Object> build(long studentId) {
        List<Map<String, Object>> studentRows = jdbcTemplate.queryForList("SELECT * FROM student WHERE id = ?", studentId);
        if (studentRows.isEmpty()) {
            return null;
        }
        Map<String, Object> studentRow = studentRows.get(0);

        List<Map<String, Object>> exerciseRows = jdbcTemplate.queryForList(
                "SELECT e.title, e.deadline, e.max_points, e.duration_minutes, s.id AS submission_id, "
                        + "s.submitted_at, s.raw_points, s.feedback, es.started_at "
                        + "FROM exercise e LEFT JOIN submission s ON s.exercise_id = e.id AND s.student_id = ? "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = e.id AND es.student_id = ? "
                        + "ORDER BY e.deadline",
                studentId, studentId);

        List<Map<String, Object>> exerciseLines = new ArrayList<>();
        BigDecimal totalGrades = BigDecimal.ZERO;
        int gradedCount = 0;
        for (Map<String, Object> exerciseRow : exerciseRows) {
            Map<String, Object> line = new LinkedHashMap<>();
            Date deadlineDate = (Date) exerciseRow.get("deadline");
            LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
            line.put("exercise", exerciseRow.get("title"));
            line.put("deadline", deadline);

            Integer durationMinutes = exerciseRow.get("duration_minutes") == null ? null
                    : ((Number) exerciseRow.get("duration_minutes")).intValue();
            Timestamp startedTimestamp = (Timestamp) exerciseRow.get("started_at");
            LocalDateTime startedAt = startedTimestamp == null ? null : startedTimestamp.toLocalDateTime();
            if (durationMinutes != null) {
                line.put("durationMinutes", durationMinutes);
            }
            if (startedAt != null) {
                line.put("startedAt", startedAt);
            }

            if (exerciseRow.get("submission_id") == null) {
                if (deadline != null && deadline.isBefore(LocalDate.now())) {
                    line.put("status", "NON RENDU");
                } else {
                    line.put("status", "À RENDRE");
                }
                line.put("grade", null);
            } else {
                LocalDateTime submittedAt = ((Timestamp) exerciseRow.get("submitted_at")).toLocalDateTime();
                line.put("submittedAt", submittedAt);
                if (durationMinutes != null && startedAt != null) {
                    long timeUsedSeconds = Math.max(0L, Duration.between(startedAt, submittedAt).getSeconds());
                    line.put("timeUsedSeconds", timeUsedSeconds);
                    line.put("timeUsedMinutes", BigDecimal.valueOf(timeUsedSeconds)
                            .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP));
                }
                line.put("late", GradeCalculator.isLate(deadline, submittedAt));
                line.put("lateDays", GradeCalculator.lateDays(deadline, submittedAt));
                if (exerciseRow.get("raw_points") == null) {
                    line.put("status", "EN ATTENTE DE CORRECTION");
                    line.put("grade", null);
                } else {
                    BigDecimal rawPoints = (BigDecimal) exerciseRow.get("raw_points");
                    BigDecimal maxPoints = (BigDecimal) exerciseRow.get("max_points");
                    BigDecimal grade = GradeCalculator.gradeOutOf20(rawPoints, maxPoints, deadline, submittedAt);
                    line.put("status", "CORRIGÉ");
                    line.put("grade", grade);
                    line.put("feedback", exerciseRow.get("feedback"));
                    totalGrades = totalGrades.add(grade);
                    gradedCount++;
                }
            }
            exerciseLines.add(line);
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("reference", studentRow.get("reference"));
        report.put("student", studentRow.get("full_name"));
        report.put("email", studentRow.get("email"));
        report.put("cohort", studentRow.get("cohort"));
        report.put("exercises", exerciseLines);
        report.put("average", gradedCount == 0 ? null
                : totalGrades.divide(new BigDecimal(gradedCount), 2, RoundingMode.HALF_UP));
        return report;
    }
}
