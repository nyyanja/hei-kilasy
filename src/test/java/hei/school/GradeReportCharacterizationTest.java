package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Characterization tests for the student transcript. They freeze the current
 * status labels, late penalty, average rounding and timed-exercise fields.
 */
@ExtendWith(MockitoExtension.class)
class GradeReportCharacterizationTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private GradeReport gradeReport;

    @Test
    void build_unknownStudent_returnsEmpty() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        assertThat(gradeReport.build(99L)).isEmpty();
    }

    @Test
    void build_lateGradedSubmission_appliesPenalty() {
        Map<String, Object> row = exerciseRow("Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("submission_id", 2L);
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 11, 2, 0)));
        row.put("raw_points", new BigDecimal("16"));
        row.put("feedback", "Bon travail.");
        givenStudentAndRows(row);

        Transcript report = gradeReport.build(2L).orElseThrow();

        assertThat(report.reference()).isEqualTo("STD24002");
        assertThat(report.student()).isEqualTo("Bob");
        assertThat(report.email()).isEqualTo("bob@etu.kilasy.test");
        assertThat(report.cohort()).isEqualTo("L3-A");

        TranscriptLine line = onlyLine(report);
        assertThat(line.exercise()).isEqualTo("Tri à bulles");
        assertThat(line.deadline()).isEqualTo(LocalDate.of(2026, 11, 10));
        assertThat(line.submittedAt()).isEqualTo(LocalDateTime.of(2026, 11, 11, 2, 0));
        assertThat(line.late()).isEqualTo(true);
        assertThat(line.lateDays()).isEqualTo(1L);
        assertThat(line.status()).isEqualTo("CORRIGÉ");
        assertThat(line.grade()).isEqualTo(new BigDecimal("14.4"));
        assertThat(line.feedback()).isEqualTo("Bon travail.");
        assertThat(report.average()).isEqualTo(new BigDecimal("14.40"));
    }

    @Test
    void build_ungradedSubmission_hasNoGradeAndNoAverage() {
        Map<String, Object> row = exerciseRow("Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("submission_id", 2L);
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 11, 2, 0)));
        row.put("raw_points", null);
        givenStudentAndRows(row);

        Transcript report = gradeReport.build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("EN ATTENTE DE CORRECTION");
        assertThat(line.grade()).isNull();
        assertThat(report.average()).isNull();
    }

    @Test
    void build_missingSubmissionPastDeadline_isNonRendu() {
        Map<String, Object> row = exerciseRow("Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2020, 1, 1)));
        row.put("submission_id", null);
        row.put("submitted_at", null);
        row.put("raw_points", null);
        givenStudentAndRows(row);

        Transcript report = gradeReport.build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("NON RENDU");
        assertThat(line.grade()).isNull();
        assertThat(line.submittedAt()).isNull();
        assertThat(report.average()).isNull();
    }

    @Test
    void build_missingSubmissionBeforeDeadline_isARendre() {
        Map<String, Object> row = exerciseRow("API REST de réservation");
        row.put("deadline", Date.valueOf(LocalDate.of(2099, 1, 1)));
        row.put("submission_id", null);
        row.put("submitted_at", null);
        row.put("raw_points", null);
        givenStudentAndRows(row);

        Transcript report = gradeReport.build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("À RENDRE");
        assertThat(line.grade()).isNull();
    }

    @Test
    void build_timedExercise_exposesDurationAndTimeUsed() {
        Map<String, Object> row = exerciseRow("Recherche dichotomique minutée");
        row.put("deadline", null);
        row.put("duration_minutes", 30);
        row.put("started_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 14, 10, 0)));
        row.put("submission_id", 13L);
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 14, 10, 12)));
        row.put("raw_points", new BigDecimal("16"));
        row.put("feedback", "Bien.");
        givenStudentAndRows(row);

        Transcript report = gradeReport.build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.deadline()).isNull();
        assertThat(line.durationMinutes()).isEqualTo(30);
        assertThat(line.startedAt()).isEqualTo(LocalDateTime.of(2026, 12, 14, 10, 0));
        assertThat(line.timeUsedSeconds()).isEqualTo(720L);
        assertThat(line.timeUsedMinutes()).isEqualTo(new BigDecimal("12.0"));
        assertThat(line.late()).isEqualTo(false);
        assertThat(line.lateDays()).isEqualTo(0L);
        assertThat(line.grade()).isEqualTo(new BigDecimal("16.0"));
    }

    @Test
    void build_average_isRoundedToTwoDecimals() {
        Map<String, Object> late = exerciseRow("Tri à bulles");
        late.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        late.put("submission_id", 2L);
        late.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 11, 2, 0)));
        late.put("raw_points", new BigDecimal("16"));

        Map<String, Object> onTime = exerciseRow("Pile et file");
        onTime.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 14)));
        onTime.put("submission_id", 3L);
        onTime.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 14, 10, 0)));
        onTime.put("raw_points", new BigDecimal("16"));

        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(studentRow()))
                .thenReturn(List.of(late, onTime));

        Transcript report = gradeReport.build(2L).orElseThrow();

        assertThat(report.average()).isEqualTo(new BigDecimal("15.20"));
    }

    private void givenStudentAndRows(Map<String, Object> row) {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(studentRow()))
                .thenReturn(List.of(row));
    }

    private Map<String, Object> studentRow() {
        Map<String, Object> student = new HashMap<>();
        student.put("reference", "STD24002");
        student.put("full_name", "Bob");
        student.put("email", "bob@etu.kilasy.test");
        student.put("cohort", "L3-A");
        return student;
    }

    private Map<String, Object> exerciseRow(String title) {
        Map<String, Object> row = new HashMap<>();
        row.put("title", title);
        row.put("max_points", new BigDecimal("20"));
        row.put("duration_minutes", null);
        row.put("started_at", null);
        return row;
    }

    private TranscriptLine onlyLine(Transcript report) {
        assertThat(report.exercises()).hasSize(1);
        return report.exercises().get(0);
    }
}
