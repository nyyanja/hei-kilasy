package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Characterization tests for the registrar CSV content. They freeze the exact
 * header, the semicolon separator and the French decimal comma.
 */
@ExtendWith(MockitoExtension.class)
class GradeExportCharacterizationTest {

    private static final String HEADER =
            "reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n";

    @Mock
    private GradeExportSource exportSource;

    @Test
    void toCsv_lateSubmission_usesFrenchDecimalCommaAndLateFlag() {
        when(exportSource.findAllForExport()).thenReturn(List.of(row("STD24002", "Bob", "L3-A",
                "Tri à bulles", LocalDate.of(2026, 11, 10),
                LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("16"))));

        String csv = new GradeExport(exportSource).toCsv();

        assertThat(csv)
                .startsWith(HEADER)
                .contains("STD24002;Bob;bob@etu.kilasy.test;L3-A;Tri à bulles;"
                        + "2026-11-10;2026-11-11 02:00:00.0;oui;14,4\n");
    }

    @Test
    void toCsv_timedExerciseWithNoDeadline_leavesDeadlineEmpty() {
        when(exportSource.findAllForExport()).thenReturn(List.of(row("STD24005", "Emma", "L3-B",
                "Recherche dichotomique minutée", null,
                LocalDateTime.of(2026, 12, 14, 10, 12), new BigDecimal("16"))));

        String csv = new GradeExport(exportSource).toCsv();

        assertThat(csv).contains(
                "STD24005;Emma;emma@etu.kilasy.test;L3-B;Recherche dichotomique minutée;"
                        + ";2026-12-14 10:12:00.0;non;16,0\n");
    }

    @Test
    void toCsv_ungradedSubmission_leavesGradeEmpty() {
        when(exportSource.findAllForExport()).thenReturn(List.of(row("STD24006", "Felix", "L3-B",
                "Tri à bulles", LocalDate.of(2026, 11, 10),
                LocalDateTime.of(2026, 11, 10, 23, 30), null)));

        String csv = new GradeExport(exportSource).toCsv();

        assertThat(csv).contains(
                "STD24006;Felix;felix@etu.kilasy.test;L3-B;Tri à bulles;"
                        + "2026-11-10;2026-11-10 23:30:00.0;non;\n");
    }

    private GradeExportRow row(String reference, String name, String cohort, String title,
                               LocalDate deadline, LocalDateTime submittedAt, BigDecimal rawPoints) {
        return new GradeExportRow(reference, name, name.toLowerCase() + "@etu.kilasy.test",
                cohort, title, deadline, submittedAt, rawPoints, new BigDecimal("20"));
    }
}
