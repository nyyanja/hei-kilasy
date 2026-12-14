package hei.school;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/**
 * Tests the two submission windows with simple, fixed dates. No Spring, no
 * database, no clock: the behaviour only depends on the arguments.
 */
class SubmissionWindowTest {

    @Test
    void fixedDeadline_submissionOnTheDeadlineDay_isOnTime() {
        SubmissionWindow window = new FixedDeadline(LocalDate.of(2026, 1, 10));

        assertThat(window.isLate(LocalDateTime.of(2026, 1, 10, 0, 0))).isFalse();
        assertThat(window.isLate(LocalDateTime.of(2026, 1, 10, 23, 59))).isFalse();
    }

    @Test
    void fixedDeadline_submissionAfterTheDeadlineDay_isLate() {
        SubmissionWindow window = new FixedDeadline(LocalDate.of(2026, 1, 10));

        assertThat(window.isLate(LocalDateTime.of(2026, 1, 11, 0, 0))).isTrue();
    }

    @Test
    void fixedDeadline_withoutDeadline_isNeverLate() {
        SubmissionWindow window = new FixedDeadline(null);

        assertThat(window.isLate(LocalDateTime.of(2030, 5, 1, 12, 0))).isFalse();
    }

    @Test
    void timeLimit_submissionBeforeTheEnd_isOnTime() {
        SubmissionWindow window = new TimeLimit(LocalDateTime.of(2026, 1, 10, 10, 0), 30);

        assertThat(window.isLate(LocalDateTime.of(2026, 1, 10, 10, 29, 59))).isFalse();
    }

    @Test
    void timeLimit_submissionExactlyAtTheEnd_isOnTime() {
        SubmissionWindow window = new TimeLimit(LocalDateTime.of(2026, 1, 10, 10, 0), 30);

        assertThat(window.isLate(LocalDateTime.of(2026, 1, 10, 10, 30))).isFalse();
    }

    @Test
    void timeLimit_submissionAfterTheEnd_isLate() {
        SubmissionWindow window = new TimeLimit(LocalDateTime.of(2026, 1, 10, 10, 0), 30);

        assertThat(window.isLate(LocalDateTime.of(2026, 1, 10, 10, 30, 1))).isTrue();
    }

    @Test
    void timeLimit_exposesTheComputedEnd() {
        TimeLimit window = new TimeLimit(LocalDateTime.of(2026, 1, 10, 10, 0), 30);

        assertThat(window.endsAt()).isEqualTo(LocalDateTime.of(2026, 1, 10, 10, 30));
    }
}
