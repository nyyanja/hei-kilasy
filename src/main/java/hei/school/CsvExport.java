package hei.school;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Grades export for the registrar's office (opened in Excel, semicolon separator).
 */
@RestController
public class CsvExport {

    private static final String CSV_HEADER =
            "reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @GetMapping("/exports/grades.csv")
    public ResponseEntity<String> export() {
        List<Map<String, Object>> exportRows = jdbcTemplate.queryForList(
                "SELECT st.reference, st.full_name, st.email, st.cohort, e.title, e.deadline, s.submitted_at, s.raw_points, e.max_points "
                        + "FROM submission s JOIN student st ON st.id = s.student_id JOIN exercise e ON e.id = s.exercise_id "
                        + "ORDER BY st.full_name, e.deadline");

        StringBuilder csv = new StringBuilder();
        csv.append(CSV_HEADER);
        for (Map<String, Object> exportRow : exportRows) {
            Date deadlineDate = (Date) exportRow.get("deadline");
            LocalDate deadline = deadlineDate == null ? null : deadlineDate.toLocalDate();
            LocalDateTime submittedAt = ((Timestamp) exportRow.get("submitted_at")).toLocalDateTime();
            boolean late = GradeCalculator.isLate(deadline, submittedAt);

            String formattedGrade = "";
            if (exportRow.get("raw_points") != null) {
                BigDecimal rawPoints = (BigDecimal) exportRow.get("raw_points");
                BigDecimal maxPoints = (BigDecimal) exportRow.get("max_points");
                BigDecimal grade = GradeCalculator.gradeOutOf20(rawPoints, maxPoints, deadline, submittedAt);
                formattedGrade = grade.toPlainString().replace('.', ',');
            }
            csv.append(exportRow.get("reference")).append(';')
                    .append(exportRow.get("full_name")).append(';')
                    .append(exportRow.get("email")).append(';')
                    .append(exportRow.get("cohort")).append(';')
                    .append(exportRow.get("title")).append(';')
                    .append(exportRow.get("deadline") == null ? "" : exportRow.get("deadline")).append(';')
                    .append(exportRow.get("submitted_at")).append(';')
                    .append(late ? "oui" : "non").append(';')
                    .append(formattedGrade).append('\n');
        }

        return ResponseEntity.ok()
                .header("Content-Type", "text/csv; charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=\"notes-kilasy.csv\"")
                .body(csv.toString());
    }
}
