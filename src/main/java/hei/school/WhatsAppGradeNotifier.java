package hei.school;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Sends the grade notification through WhatsApp.
 *
 * <p>Enabled with {@code kilasy.whatsapp.enabled=true}. It reuses the text
 * message gateway, as suggested by the {@link SmsSender} port.
 */
@Component
@ConditionalOnProperty(name = "kilasy.whatsapp.enabled", havingValue = "true")
public class WhatsAppGradeNotifier implements GradeNotifier {

    private final SmsSender messageSender;

    public WhatsAppGradeNotifier(SmsSender messageSender) {
        this.messageSender = messageSender;
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        if (student.phone() == null || student.phone().isBlank()) {
            return;
        }
        String text = "Votre note pour « " + grade.exerciseTitle() + " » est disponible : "
                + grade.value().toPlainString().replace('.', ',') + "/20.";
        messageSender.send(student.phone(), text);
    }
}
