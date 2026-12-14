package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Characterization tests for the student transcript. They freeze the current
 * status labels, late penalty, average rounding and timed-exercise fields.
 */
@ExtendWith(MockitoExtension.class)
class GradeReportCharacterizationTest {

    private static final Student BOB = new Student(2L, "STD24002", "Bob",
            "bob@etu.kilasy.test", "+261 34 00 000 02", "L3-A");

    @Mock
    private StudentSubmissions studentSubmissions;

    @Test
    void build_unknownStudent_returnsEmpty() {
        when(studentSubmissions.findStudent(99L)).thenReturn(Optional.empty());

        assertThat(new GradeReport(studentSubmissions).build(99L)).isEmpty();
    }

    @Test
    void build_lateGradedSubmission_appliesPenalty() {
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(row(
                "Tri à bulles", LocalDate.of(2026, 11, 10),
                LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("16"), "Bon travail.")));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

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
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(row(
                "Tri à bulles", LocalDate.of(2026, 11, 10),
                LocalDateTime.of(2026, 11, 11, 2, 0), null, null)));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("EN ATTENTE DE CORRECTION");
        assertThat(line.grade()).isNull();
        assertThat(report.average()).isNull();
    }

    @Test
    void build_missingSubmissionPastDeadline_isNonRendu() {
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(new StudentSubmissionRow(
                "Tri à bulles", LocalDate.of(2020, 1, 1), new BigDecimal("20"),
                null, null, null, null, null, null)));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("NON RENDU");
        assertThat(line.grade()).isNull();
        assertThat(line.submittedAt()).isNull();
        assertThat(report.average()).isNull();
    }

    @Test
    void build_missingSubmissionBeforeDeadline_isARendre() {
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(new StudentSubmissionRow(
                "API REST de réservation", LocalDate.of(2099, 1, 1), new BigDecimal("20"),
                null, null, null, null, null, null)));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

        TranscriptLine line = onlyLine(report);
        assertThat(line.status()).isEqualTo("À RENDRE");
        assertThat(line.grade()).isNull();
    }

    @Test
    void build_timedExercise_exposesDurationAndTimeUsed() {
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(new StudentSubmissionRow(
                "Recherche dichotomique minutée", null, new BigDecimal("20"),
                30, 13L, LocalDateTime.of(2026, 12, 14, 10, 12),
                new BigDecimal("16"), "Bien.", LocalDateTime.of(2026, 12, 14, 10, 0))));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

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
        when(studentSubmissions.findStudent(2L)).thenReturn(Optional.of(BOB));
        when(studentSubmissions.findByStudent(2L)).thenReturn(List.of(
                row("Tri à bulles", LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("16"), null),
                row("Pile et file", LocalDate.of(2026, 11, 14),
                        LocalDateTime.of(2026, 11, 14, 10, 0), new BigDecimal("16"), null)));

        Transcript report = new GradeReport(studentSubmissions).build(2L).orElseThrow();

        assertThat(report.average()).isEqualTo(new BigDecimal("15.20"));
    }

    private StudentSubmissionRow row(String title, LocalDate deadline, LocalDateTime submittedAt,
                                     BigDecimal rawPoints, String feedback) {
        return new StudentSubmissionRow(title, deadline, new BigDecimal("20"),
                null, 2L, submittedAt, rawPoints, feedback, null);
    }

    private TranscriptLine onlyLine(Transcript report) {
        assertThat(report.exercises()).hasSize(1);
        return report.exercises().get(0);
    }
}
