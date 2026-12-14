package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class EmailGradeNotifierTest {

    private static final Student BOB = new Student(2L, "STD24002", "Bob Martin",
            "bob@etu.kilasy.test", "+261 34 00 000 02", "L3-A");

    @Mock
    private JavaMailSender mailSender;

    @Test
    void gradePublished_lateGrade_sendsSubjectPenaltyAndFeedback() {
        EmailGradeNotifier notifier = new EmailGradeNotifier(mailSender);
        Grade grade = new Grade(2L, "Tri à bulles", new BigDecimal("14.4"),
                new BigDecimal("16.0"), new BigDecimal("20"), true, 1L, "Bon travail.");

        notifier.gradePublished(BOB, grade);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertThat(message.getTo()).containsExactly("bob@etu.kilasy.test");
        assertThat(message.getSubject()).isEqualTo("Kilasy : nouvelle note pour Tri à bulles");
        assertThat(message.getText())
                .contains("Bonjour Bob,")
                .contains("Ta note pour « Tri à bulles » est disponible : 14.4/20.")
                .contains("Une pénalité de retard de 10 % a été appliquée (1 jour(s) de retard).")
                .contains("Commentaire de l'enseignant : Bon travail.")
                .endsWith("L'équipe Kilasy");
    }

    @Test
    void gradePublished_onTimeGrade_hasNoPenalty() {
        EmailGradeNotifier notifier = new EmailGradeNotifier(mailSender);
        Grade grade = new Grade(2L, "Tri à bulles", new BigDecimal("16.0"),
                new BigDecimal("16.0"), new BigDecimal("20"), false, 0L, null);

        notifier.gradePublished(BOB, grade);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getText()).doesNotContain("pénalité");
    }
}
