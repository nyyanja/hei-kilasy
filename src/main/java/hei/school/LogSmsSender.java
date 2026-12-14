package hei.school;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Simulated SMS provider: writes the message to the application logs.
 *
 * <p>Selected with {@code kilasy.sms.provider=log} (the default). A real
 * provider only needs another {@link SmsSender} implementation and a different
 * value for this property.
 */
@Component
@ConditionalOnProperty(name = "kilasy.sms.provider", havingValue = "log", matchIfMissing = true)
public class LogSmsSender implements SmsSender {

    private static final Logger LOGGER = LoggerFactory.getLogger(LogSmsSender.class);

    @Value("${kilasy.sms.simulate-failure:false}")
    private boolean simulateFailure;

    @Override
    public void send(String phoneNumber, String message) {
        if (simulateFailure) {
            throw new IllegalStateException("Panne simulée du fournisseur SMS");
        }
        LOGGER.info("[SMS] {} : {}", phoneNumber, message);
    }
}
