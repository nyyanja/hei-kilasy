package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SmsGradeNotifierTest {

    @Mock
    private SmsSender smsSender;

    @Test
    void gradePublished_withPhone_sendsFrenchFormattedGrade() {
        SmsGradeNotifier notifier = new SmsGradeNotifier(smsSender);
        Student bob = new Student(2L, "STD24002", "Bob Martin", "bob@etu.kilasy.test",
                "+261 34 00 000 02", "L3-A");
        Grade grade = new Grade(2L, "Tri à bulles", new BigDecimal("14.4"),
                new BigDecimal("16"), new BigDecimal("20"), true, 1L, null);

        notifier.gradePublished(bob, grade);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(smsSender).send(org.mockito.ArgumentMatchers.eq("+261 34 00 000 02"), text.capture());
        assertThat(text.getValue())
                .isEqualTo("Votre note pour « Tri à bulles » est disponible : 14,4/20.");
    }

    @Test
    void gradePublished_withoutPhone_sendsNothing() {
        SmsGradeNotifier notifier = new SmsGradeNotifier(smsSender);
        Student noPhone = new Student(2L, "STD24002", "Bob Martin", "bob@etu.kilasy.test",
                null, "L3-A");
        Grade grade = new Grade(2L, "Tri à bulles", new BigDecimal("14.4"),
                new BigDecimal("16"), new BigDecimal("20"), true, 1L, null);

        notifier.gradePublished(noPhone, grade);

        verifyNoInteractions(smsSender);
    }
}
