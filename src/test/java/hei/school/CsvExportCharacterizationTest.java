package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Characterization tests for the registrar CSV export. They freeze the exact
 * header, the semicolon separator and the French decimal comma.
 */
@ExtendWith(MockitoExtension.class)
class CsvExportCharacterizationTest {

    private static final String HEADER =
            "reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n";

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private CsvExport csvExport;

    @Test
    void export_lateSubmission_usesFrenchDecimalCommaAndLateFlag() {
        Map<String, Object> row = submissionRow("STD24002", "Bob", "L3-A", "Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 11, 2, 0)));
        row.put("raw_points", new BigDecimal("16"));
        row.put("max_points", new BigDecimal("20"));
        givenRows(row);

        ResponseEntity<String> response = csvExport.export();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getContentDisposition().getFilename())
                .isEqualTo("notes-kilasy.csv");
        assertThat(response.getBody())
                .startsWith(HEADER)
                .contains("STD24002;Bob;bob@etu.kilasy.test;L3-A;Tri à bulles;"
                        + "2026-11-10;2026-11-11 02:00:00.0;oui;14,4\n");
    }

    @Test
    void export_timedExerciseWithNoDeadline_leavesDeadlineEmpty() {
        Map<String, Object> row = submissionRow("STD24005", "Emma", "L3-B",
                "Recherche dichotomique minutée");
        row.put("deadline", null);
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 12, 14, 10, 12)));
        row.put("raw_points", new BigDecimal("16"));
        row.put("max_points", new BigDecimal("20"));
        givenRows(row);

        ResponseEntity<String> response = csvExport.export();

        assertThat(response.getBody()).contains(
                "STD24005;Emma;emma@etu.kilasy.test;L3-B;Recherche dichotomique minutée;"
                        + ";2026-12-14 10:12:00.0;non;16,0\n");
    }

    @Test
    void export_ungradedSubmission_leavesGradeEmpty() {
        Map<String, Object> row = submissionRow("STD24006", "Felix", "L3-B", "Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 10, 23, 30)));
        row.put("raw_points", null);
        row.put("max_points", new BigDecimal("20"));
        givenRows(row);

        ResponseEntity<String> response = csvExport.export();

        assertThat(response.getBody()).contains(
                "STD24006;Felix;felix@etu.kilasy.test;L3-B;Tri à bulles;"
                        + "2026-11-10;2026-11-10 23:30:00.0;non;\n");
    }

    private void givenRows(Map<String, Object> row) {
        when(jdbcTemplate.queryForList(anyString())).thenReturn(List.of(row));
    }

    private Map<String, Object> submissionRow(String reference, String name, String cohort, String title) {
        Map<String, Object> row = new HashMap<>();
        row.put("reference", reference);
        row.put("full_name", name);
        row.put("email", name.toLowerCase() + "@etu.kilasy.test");
        row.put("cohort", cohort);
        row.put("title", title);
        return row;
    }
}
