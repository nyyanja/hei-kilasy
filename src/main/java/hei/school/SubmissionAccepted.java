package hei.school;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Result of accepting a student submission.
 */
public record SubmissionAccepted(
        long id,
        LocalDateTime submittedAt,
        boolean late,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer durationMinutes,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long timeUsedSeconds,
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal timeUsedMinutes,
        String message) {
}
