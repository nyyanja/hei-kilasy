package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Conversion of points earned on an exercise scale to a grade out of 20.
 *
 * <p>This class contains no deadline, persistence or notification logic: it
 * only answers "what is this score out of 20?".
 */
public final class Grades {

    public static final BigDecimal GRADE_SCALE = new BigDecimal("20");
    private static final int GRADE_DECIMALS = 1;

    private Grades() {
    }

    /**
     * Converts raw points to a grade out of 20, rounded to one decimal with
     * {@link RoundingMode#HALF_UP}.
     *
     * @throws IllegalArgumentException when the maximum is not strictly positive
     */
    public static BigDecimal outOf20(BigDecimal rawPoints, BigDecimal maxPoints) {
        Objects.requireNonNull(rawPoints, "rawPoints");
        Objects.requireNonNull(maxPoints, "maxPoints");
        if (maxPoints.signum() <= 0) {
            throw new IllegalArgumentException("maxPoints must be strictly positive");
        }
        return rawPoints
                .multiply(GRADE_SCALE)
                .divide(maxPoints, GRADE_DECIMALS, RoundingMode.HALF_UP);
    }
}
