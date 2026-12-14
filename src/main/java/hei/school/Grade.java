package hei.school;

import java.math.BigDecimal;

/**
 * A published grade, with everything a notification channel needs to know.
 */
public record Grade(
        long submissionId,
        String exerciseTitle,
        BigDecimal value,
        BigDecimal rawPoints,
        BigDecimal maxPoints,
        boolean late,
        long lateDays,
        String feedback) {
}
