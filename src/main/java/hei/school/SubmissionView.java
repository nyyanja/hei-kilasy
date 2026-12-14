package hei.school;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Everything the submission detail endpoint needs, loaded in one query.
 */
public record SubmissionView(
        long id,
        String title,
        long studentId,
        String content,
        String repoUrl,
        LocalDateTime submittedAt,
        LocalDate deadline,
        BigDecimal maxPoints,
        Integer durationMinutes,
        LocalDateTime startedAt,
        BigDecimal rawPoints,
        String feedback) {
}
