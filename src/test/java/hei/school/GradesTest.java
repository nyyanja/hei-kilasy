package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class GradesTest {

    @Test
    void outOf20_convertsPointsFromAnyScaleToOneDecimal() {
        assertThat(Grades.outOf20(new BigDecimal("16"), new BigDecimal("20")))
                .isEqualTo(new BigDecimal("16.0"));
        assertThat(Grades.outOf20(new BigDecimal("8.5"), new BigDecimal("10")))
                .isEqualTo(new BigDecimal("17.0"));
        assertThat(Grades.outOf20(new BigDecimal("33"), new BigDecimal("40")))
                .isEqualTo(new BigDecimal("16.5"));
    }

    @Test
    void outOf20_roundsHalfUpToOneDecimal() {
        assertThat(Grades.outOf20(new BigDecimal("1"), new BigDecimal("3")))
                .isEqualTo(new BigDecimal("6.7"));
        assertThat(Grades.outOf20(new BigDecimal("2"), new BigDecimal("3")))
                .isEqualTo(new BigDecimal("13.3"));
        assertThat(Grades.outOf20(new BigDecimal("13.75"), new BigDecimal("20")))
                .isEqualTo(new BigDecimal("13.8"));
        assertThat(Grades.outOf20(new BigDecimal("13.74"), new BigDecimal("20")))
                .isEqualTo(new BigDecimal("13.7"));
    }

    @Test
    void outOf20_rejectsNonPositiveMaximum() {
        assertThatThrownBy(() -> Grades.outOf20(BigDecimal.TEN, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
