package hei.school;

/**
 * Port for sending an SMS.
 *
 * <p>The grading code only depends on this interface. A real provider
 * (Twilio, WhatsApp, ...) can be plugged in later by adding another
 * implementation, without touching the grading code.
 */
public interface SmsSender {

    /**
     * Sends a text message to the given phone number.
     *
     * @throws RuntimeException when the provider cannot send the message
     */
    void send(String phoneNumber, String message);
}
