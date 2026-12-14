package hei.school;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Detailed view of a submission and its current grade, if any.
 */
public record SubmissionDetail(
        long id,
        String exercise,
        long studentId,
        String content,
        String repoUrl,
        LocalDateTime submittedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer durationMinutes,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime startedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long timeUsedSeconds,
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal timeUsedMinutes,
        boolean late,
        long lateDays,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double rawPoints,
        @JsonInclude(JsonInclude.Include.NON_NULL) Double grade,
        @JsonInclude(JsonInclude.Include.NON_NULL) String feedback) {
}
