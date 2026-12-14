package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WhatsAppGradeNotifierTest {

    @Mock
    private SmsSender messageSender;

    @Test
    void gradePublished_withPhone_sendsTheFrenchFormattedGrade() {
        WhatsAppGradeNotifier notifier = new WhatsAppGradeNotifier(messageSender);
        Student emma = new Student(5L, "STD24005", "Emma", "emma@etu.kilasy.test",
                "+261 34 00 000 05", "L3-B");
        Grade grade = new Grade(13L, "Recherche dichotomique minutée", new BigDecimal("16.0"),
                new BigDecimal("16"), new BigDecimal("20"), false, 0L, null);

        notifier.gradePublished(emma, grade);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(messageSender).send(org.mockito.ArgumentMatchers.eq("+261 34 00 000 05"), text.capture());
        assertThat(text.getValue()).isEqualTo(
                "Votre note pour « Recherche dichotomique minutée » est disponible : 16,0/20.");
    }
}
