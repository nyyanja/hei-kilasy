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
 * Single database access point for submissions. Every read of
 * {@code raw_points} and {@code max_points} goes through this class.
 */
@Repository
public class SubmissionRepository
        implements StudentSubmissions, GradeExportSource, SubmissionDetailsQuery {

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

    @Override
    public Optional<Student> findStudent(long studentId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, reference, full_name, email, phone, cohort FROM student WHERE id = ?",
                studentId);
        return rows.stream().findFirst().map(row -> new Student(
                ((Number) row.get("id")).longValue(),
                (String) row.get("reference"),
                (String) row.get("full_name"),
                (String) row.get("email"),
                (String) row.get("phone"),
                (String) row.get("cohort")));
    }

    @Override
    public List<StudentSubmissionRow> findByStudent(long studentId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT e.title, e.deadline, e.max_points, e.duration_minutes, s.id AS submission_id, "
                        + "s.submitted_at, s.raw_points, s.feedback, es.started_at "
                        + "FROM exercise e LEFT JOIN submission s ON s.exercise_id = e.id AND s.student_id = ? "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = e.id AND es.student_id = ? "
                        + "ORDER BY e.deadline",
                studentId, studentId);
        return rows.stream().map(this::toStudentSubmissionRow).toList();
    }

    @Override
    public List<GradeExportRow> findAllForExport() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT st.reference, st.full_name, st.email, st.cohort, e.title, e.deadline, "
                        + "s.submitted_at, s.raw_points, e.max_points "
                        + "FROM submission s JOIN student st ON st.id = s.student_id "
                        + "JOIN exercise e ON e.id = s.exercise_id "
                        + "ORDER BY st.full_name, e.deadline");
        return rows.stream().map(this::toGradeExportRow).toList();
    }

    @Override
    public Optional<SubmissionView> findDetailsById(long submissionId) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT s.id, s.student_id, s.content, s.repo_url, s.submitted_at, s.raw_points, s.feedback, "
                        + "e.title, e.deadline, e.max_points, e.duration_minutes, es.started_at "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id "
                        + "LEFT JOIN exercise_start es ON es.exercise_id = s.exercise_id "
                        + "AND es.student_id = s.student_id WHERE s.id = ?",
                submissionId);
        return rows.stream().findFirst().map(this::toSubmissionView);
    }

    private SubmissionToGrade toSubmissionToGrade(Map<String, Object> row) {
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
                toLocalDate((Date) row.get("deadline")),
                toLocalDateTime((Timestamp) row.get("submitted_at")));
    }

    private StudentSubmissionRow toStudentSubmissionRow(Map<String, Object> row) {
        Number submissionId = (Number) row.get("submission_id");
        Number rawPoints = (Number) row.get("raw_points");
        return new StudentSubmissionRow(
                (String) row.get("title"),
                toLocalDate((Date) row.get("deadline")),
                (BigDecimal) row.get("max_points"),
                toInteger(row.get("duration_minutes")),
                submissionId == null ? null : submissionId.longValue(),
                toLocalDateTime((Timestamp) row.get("submitted_at")),
                rawPoints == null ? null : (BigDecimal) row.get("raw_points"),
                (String) row.get("feedback"),
                toLocalDateTime((Timestamp) row.get("started_at")));
    }

    private GradeExportRow toGradeExportRow(Map<String, Object> row) {
        return new GradeExportRow(
                (String) row.get("reference"),
                (String) row.get("full_name"),
                (String) row.get("email"),
                (String) row.get("cohort"),
                (String) row.get("title"),
                toLocalDate((Date) row.get("deadline")),
                toLocalDateTime((Timestamp) row.get("submitted_at")),
                (BigDecimal) row.get("raw_points"),
                (BigDecimal) row.get("max_points"));
    }

    private SubmissionView toSubmissionView(Map<String, Object> row) {
        return new SubmissionView(
                ((Number) row.get("id")).longValue(),
                (String) row.get("title"),
                ((Number) row.get("student_id")).longValue(),
                (String) row.get("content"),
                (String) row.get("repo_url"),
                toLocalDateTime((Timestamp) row.get("submitted_at")),
                toLocalDate((Date) row.get("deadline")),
                (BigDecimal) row.get("max_points"),
                toInteger(row.get("duration_minutes")),
                toLocalDateTime((Timestamp) row.get("started_at")),
                (BigDecimal) row.get("raw_points"),
                (String) row.get("feedback"));
    }

    private LocalDate toLocalDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private Integer toInteger(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }
}
