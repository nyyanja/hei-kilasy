package hei.school;

/**
 * Result of grading a submission, returned to the teacher.
 */
public record GradeResult(
        long id,
        double rawPoints,
        double maxPoints,
        double grade,
        boolean late,
        long lateDays,
        String feedback,
        boolean smsSent) {
}
