package hei.school;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Grades a submission: applies the business rules, stores the grade and
 * publishes it to the student.
 *
 * <p>This service knows nothing about HTTP, SQL or mail libraries. It depends
 * on {@link SubmissionRepository} and on the {@link GradeNotifier} port.
 */
@Service
public class GradingService {

    private static final Logger LOGGER = LoggerFactory.getLogger(GradingService.class);

    private final SubmissionRepository submissions;
    private final GradeNotifier gradeNotifier;

    public GradingService(SubmissionRepository submissions, GradeNotifier gradeNotifier) {
        this.submissions = submissions;
        this.gradeNotifier = gradeNotifier;
    }

    public GradeResult grade(long submissionId, double points, String feedback) {
        SubmissionToGrade submission = submissions.findForGrading(submissionId)
                .orElseThrow(SubmissionNotFoundException::new);
        BigDecimal maxPoints = submission.maxPoints();
        if (points < 0 || points > maxPoints.doubleValue()) {
            throw new InvalidPointsException(maxPoints.doubleValue());
        }

        BigDecimal rawPoints = BigDecimal.valueOf(points);
        BigDecimal gradeValue = GradeCalculator.gradeOutOf20(
                rawPoints, maxPoints, submission.deadline(), submission.submittedAt());
        long lateDays = GradeCalculator.lateDays(submission.deadline(), submission.submittedAt());
        boolean late = lateDays > 0;

        Grade grade = new Grade(submissionId, submission.exerciseTitle(), gradeValue,
                rawPoints, maxPoints, late, lateDays, feedback);
        submissions.saveGrade(submissionId, rawPoints, feedback);
        publish(submission.student(), grade);

        return new GradeResult(submissionId, points, maxPoints.doubleValue(),
                gradeValue.doubleValue(), late, lateDays, feedback);
    }

    private void publish(Student student, Grade grade) {
        try {
            gradeNotifier.gradePublished(student, grade);
        } catch (RuntimeException ex) {
            // Notifications are best effort: the grade is already stored.
            LOGGER.warn("Échec de la publication de la note {}", grade.submissionId(), ex);
        }
    }
}
