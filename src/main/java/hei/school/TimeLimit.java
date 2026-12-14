package hei.school;

import java.time.LocalDateTime;

/**
 * Window defined by a countdown that starts when the student opens the
 * exercise. A submission exactly at the end is still accepted.
 */
public final class TimeLimit implements SubmissionWindow {

    private final LocalDateTime startedAt;
    private final int durationMinutes;

    public TimeLimit(LocalDateTime startedAt, int durationMinutes) {
        this.startedAt = startedAt;
        this.durationMinutes = durationMinutes;
    }

    @Override
    public boolean isLate(LocalDateTime submittedAt) {
        return submittedAt.isAfter(endsAt());
    }

    public LocalDateTime endsAt() {
        return startedAt.plusMinutes(durationMinutes);
    }
}
