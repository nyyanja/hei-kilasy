package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Computes the grade out of 20, including the late-submission penalty.
 *
 * <p>A submission handed in after the deadline loses 10% of its grade per
 * started day of lateness, with a maximum penalty of 50%. The whole deadline
 * day counts as on time, so a submission made at 23:30 on the deadline day is
 * not penalised. A null deadline means the exercise has no deadline (for
 * example a duration-only exercise), so no late penalty is applied. This class
 * is the single source of truth used by the correction, the transcript and the
 * CSV export.
 */
public final class GradeCalculator {

    private static final BigDecimal MAX_GRADE = new BigDecimal("20");
    private static final BigDecimal PENALTY_PER_DAY = new BigDecimal("0.10");
    private static final BigDecimal MAX_PENALTY = new BigDecimal("0.50");
    private static final BigDecimal ONE = BigDecimal.ONE;

    private GradeCalculator() {
    }

    /**
     * Number of started days of lateness, or 0 when the submission is on time.
     */
    public static long lateDays(LocalDate deadline, LocalDateTime submittedAt) {
        if (deadline == null) {
            return 0L;
        }
        long days = ChronoUnit.DAYS.between(deadline, submittedAt.toLocalDate());
        return Math.max(0L, days);
    }

    public static boolean isLate(LocalDate deadline, LocalDateTime submittedAt) {
        return lateDays(deadline, submittedAt) > 0;
    }

    /**
     * Penalty rate between 0 and 0.5 (10% per started day, capped at 50%).
     */
    public static BigDecimal penaltyRate(long lateDays) {
        if (lateDays <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal rate = PENALTY_PER_DAY.multiply(BigDecimal.valueOf(lateDays));
        return rate.min(MAX_PENALTY);
    }

    /**
     * Grade out of 20, rounded to one decimal, with the late penalty applied.
     * The result is never negative.
     */
    public static BigDecimal gradeOutOf20(BigDecimal rawPoints, BigDecimal maxPoints,
                                          LocalDate deadline, LocalDateTime submittedAt) {
        BigDecimal baseGrade = rawPoints
                .multiply(MAX_GRADE)
                .divide(maxPoints, 1, RoundingMode.HALF_UP);
        BigDecimal factor = ONE.subtract(penaltyRate(lateDays(deadline, submittedAt)));
        BigDecimal grade = baseGrade.multiply(factor).setScale(1, RoundingMode.HALF_UP);
        return grade.max(BigDecimal.ZERO);
    }
}
