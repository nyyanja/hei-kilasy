package hei.school;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One exercise line of a transcript. Optional fields are absent from the JSON
 * response instead of being serialized as {@code null}, which keeps the
 * existing API shape.
 */
public record TranscriptLine(
        String exercise,
        LocalDate deadline,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer durationMinutes,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime startedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime submittedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long timeUsedSeconds,
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal timeUsedMinutes,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean late,
        @JsonInclude(JsonInclude.Include.NON_NULL) Long lateDays,
        String status,
        BigDecimal grade,
        @JsonInclude(JsonInclude.Include.NON_NULL) String feedback) {
}
