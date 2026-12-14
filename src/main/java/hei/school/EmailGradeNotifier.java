package hei.school;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Sends the grade notification by email.
 */
@Component
public class EmailGradeNotifier implements GradeNotifier {

    private final JavaMailSender mailSender;

    public EmailGradeNotifier(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        String firstName = student.fullName().split(" ")[0];
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom("notes@kilasy.test");
        message.setTo(student.email());
        message.setSubject("Kilasy : nouvelle note pour " + grade.exerciseTitle());
        message.setText(emailText(grade, firstName));
        mailSender.send(message);
    }

    private String emailText(Grade grade, String firstName) {
        StringBuilder text = new StringBuilder()
                .append("Bonjour ").append(firstName).append(",\n\n")
                .append("Ta note pour « ").append(grade.exerciseTitle())
                .append(" » est disponible : ").append(grade.value()).append("/20.\n");
        if (grade.late()) {
            text.append("\nUne pénalité de retard de ")
                    .append(GradeCalculator.penaltyRate(grade.lateDays())
                            .movePointRight(2).stripTrailingZeros().toPlainString())
                    .append(" % a été appliquée (")
                    .append(grade.lateDays())
                    .append(" jour(s) de retard).\n");
        }
        if (grade.feedback() != null && !grade.feedback().isBlank()) {
            text.append("\nCommentaire de l'enseignant : ").append(grade.feedback()).append('\n');
        }
        return text.append("\nL'équipe Kilasy").toString();
    }
}
