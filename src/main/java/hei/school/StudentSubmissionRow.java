package hei.school;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * One exercise/submission row needed by the student transcript.
 */
public record StudentSubmissionRow(
        String title,
        LocalDate deadline,
        BigDecimal maxPoints,
        Integer durationMinutes,
        Long submissionId,
        LocalDateTime submittedAt,
        BigDecimal rawPoints,
        String feedback,
        LocalDateTime startedAt) {
}
