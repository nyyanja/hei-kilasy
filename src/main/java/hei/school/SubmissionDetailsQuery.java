package hei.school;

import java.util.Optional;

/**
 * Client-specific view of a submission, used by the submission detail
 * endpoint.
 */
public interface SubmissionDetailsQuery {

    Optional<SubmissionView> findDetailsById(long submissionId);
}
