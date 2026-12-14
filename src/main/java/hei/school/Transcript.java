package hei.school;

import java.math.BigDecimal;
import java.util.List;

/**
 * Grade transcript returned for one student.
 */
public record Transcript(
        String reference,
        String student,
        String email,
        String cohort,
        List<TranscriptLine> exercises,
        BigDecimal average) {
}
