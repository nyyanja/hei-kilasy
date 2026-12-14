package hei.school;

/**
 * Port for telling a student that a grade has been published.
 *
 * <p>Notification channels (email, SMS, WhatsApp, ...) implement this
 * interface. The grading service depends only on this port.
 */
public interface GradeNotifier {

    void gradePublished(Student student, Grade grade);
}
