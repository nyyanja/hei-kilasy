package hei.school;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;

import org.springframework.stereotype.Service;

/**
 * Grades export for the registrar's office (opened in Excel, semicolon
 * separator).
 */
@Service
public class GradeExport {

    private static final String CSV_HEADER =
            "reference;etudiant;email;promotion;exercice;echeance;soumis_le;en_retard;note_sur_20\n";

    private final GradeExportSource exportSource;

    public GradeExport(GradeExportSource exportSource) {
        this.exportSource = exportSource;
    }

    public String toCsv() {
        List<GradeExportRow> exportRows = exportSource.findAllForExport();
        StringBuilder csv = new StringBuilder();
        csv.append(CSV_HEADER);
        for (GradeExportRow row : exportRows) {
            boolean late = GradeCalculator.isLate(row.deadline(), row.submittedAt());
            String formattedGrade = "";
            if (row.rawPoints() != null) {
                BigDecimal grade = GradeCalculator.gradeOutOf20(
                        row.rawPoints(), row.maxPoints(), row.deadline(), row.submittedAt());
                formattedGrade = grade.toPlainString().replace('.', ',');
            }
            csv.append(row.reference()).append(';')
                    .append(row.fullName()).append(';')
                    .append(row.email()).append(';')
                    .append(row.cohort()).append(';')
                    .append(row.title()).append(';')
                    .append(row.deadline() == null ? "" : row.deadline()).append(';')
                    .append(Timestamp.valueOf(row.submittedAt())).append(';')
                    .append(late ? "oui" : "non").append(';')
                    .append(formattedGrade).append('\n');
        }
        return csv.toString();
    }
}
