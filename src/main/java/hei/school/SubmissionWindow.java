package hei.school;

import java.time.LocalDateTime;

/**
 * Rule that decides whether a submission is outside the allowed window.
 */
public interface SubmissionWindow {

    boolean isLate(LocalDateTime submittedAt);
}
