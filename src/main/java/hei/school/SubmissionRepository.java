package hei.school;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Database access for submissions. Controllers and services do not read
 * {@code raw_points} or {@code max_points} themselves.
 */
@Repository
public class SubmissionRepository {

    private final JdbcTemplate jdbcTemplate;

    public SubmissionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<SubmissionToGrade> findForGrading(long submissionId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT s.id AS submission_id, s.submitted_at, e.title, e.deadline, e.max_points, "
                        + "st.id AS student_id, st.reference, st.full_name, st.email, st.phone, st.cohort "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id "
                        + "JOIN student st ON st.id = s.student_id WHERE s.id = ?",
                submissionId);
        return rows.stream().findFirst().map(this::toSubmissionToGrade);
    }

    public void saveGrade(long submissionId, BigDecimal rawPoints, String feedback) {
        jdbcTemplate.update(
                "UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?",
                rawPoints, feedback, submissionId);
    }

    private SubmissionToGrade toSubmissionToGrade(Map<String, Object> row) {
        Date deadlineDate = (Date) row.get("deadline");
        LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
        LocalDateTime submittedAt = ((Timestamp) row.get("submitted_at")).toLocalDateTime();
        Student student = new Student(
                ((Number) row.get("student_id")).longValue(),
                (String) row.get("reference"),
                (String) row.get("full_name"),
                (String) row.get("email"),
                (String) row.get("phone"),
                (String) row.get("cohort"));
        return new SubmissionToGrade(
                ((Number) row.get("submission_id")).longValue(),
                student,
                (String) row.get("title"),
                (BigDecimal) row.get("max_points"),
                deadline,
                submittedAt);
    }
}
