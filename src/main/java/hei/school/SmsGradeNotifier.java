package hei.school;

import org.springframework.stereotype.Component;

/**
 * Sends the grade notification by SMS, when the student has a phone number.
 */
@Component
public class SmsGradeNotifier implements GradeNotifier {

    private final SmsSender smsSender;

    public SmsGradeNotifier(SmsSender smsSender) {
        this.smsSender = smsSender;
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        if (student.phone() == null || student.phone().isBlank()) {
            return;
        }
        String text = "Votre note pour « " + grade.exerciseTitle() + " » est disponible : "
                + grade.value().toPlainString().replace('.', ',') + "/20.";
        smsSender.send(student.phone(), text);
    }
}
