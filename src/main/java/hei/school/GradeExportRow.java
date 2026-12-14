package hei.school;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One row of the registrar's grade export.
 */
public record GradeExportRow(
        String reference,
        String fullName,
        String email,
        String cohort,
        String title,
        LocalDate deadline,
        LocalDateTime submittedAt,
        BigDecimal rawPoints,
        BigDecimal maxPoints) {
}
