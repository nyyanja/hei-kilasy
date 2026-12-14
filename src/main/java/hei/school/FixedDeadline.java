package hei.school;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Window defined by a calendar deadline. The whole deadline day is on time, so
 * a submission at 23:30 on the deadline day is not late. A null deadline means
 * there is no fixed deadline.
 */
public final class FixedDeadline implements SubmissionWindow {

    private final LocalDate deadline;

    public FixedDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    @Override
    public boolean isLate(LocalDateTime submittedAt) {
        return deadline != null && submittedAt.toLocalDate().isAfter(deadline);
    }
}
