package hei.school;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Everything the grading service needs about a submission.
 */
public record SubmissionToGrade(
        long submissionId,
        Student student,
        String exerciseTitle,
        BigDecimal maxPoints,
        LocalDate deadline,
        LocalDateTime submittedAt) {
}
