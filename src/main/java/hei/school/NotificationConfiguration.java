package hei.school;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Wires all notification channels behind the single {@link GradeNotifier}
 * injected into the grading service.
 */
@Configuration
public class NotificationConfiguration {

    @Bean
    @Primary
    public GradeNotifier gradeNotifier(EmailGradeNotifier emailGradeNotifier,
                                       SmsGradeNotifier smsGradeNotifier) {
        return new CompositeGradeNotifier(List.of(emailGradeNotifier, smsGradeNotifier));
    }
}
