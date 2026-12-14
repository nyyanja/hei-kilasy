package hei.school;

/**
 * Student information needed when a grade is published.
 */
public record Student(
        long id,
        String reference,
        String fullName,
        String email,
        String phone,
        String cohort) {
}
