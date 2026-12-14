package hei.school;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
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
                                       SmsGradeNotifier smsGradeNotifier,
                                       ObjectProvider<WhatsAppGradeNotifier> whatsAppGradeNotifier) {
        List<GradeNotifier> channels = new ArrayList<>();
        channels.add(emailGradeNotifier);
        channels.add(smsGradeNotifier);
        whatsAppGradeNotifier.ifAvailable(channels::add);
        return new CompositeGradeNotifier(channels);
    }
}
