package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/**
 * Characterization tests: they freeze the behaviour of the current grading
 * endpoint, including its known side effects (email + SMS) and its current
 * weaknesses (a mail failure is not isolated).
 */
@ExtendWith(MockitoExtension.class)
class SubmissionControllerCharacterizationTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private SmsSender smsSender;

    @InjectMocks
    private SubmissionController controller;

    @Test
    void grade_lateSubmission_appliesPenaltyAndSendsEmailAndSms() {
        givenSubmission(submissionRow());

        ResponseEntity<?> response = controller.grade(2L,
                Map.<String, Object>of("points", 16, "feedback", "Bon travail."));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        Map<String, Object> body = body(response);
        assertThat(body.get("grade")).isEqualTo(14.4);
        assertThat(body.get("late")).isEqualTo(true);
        assertThat(body.get("lateDays")).isEqualTo(1L);
        assertThat(body.get("smsSent")).isEqualTo(true);
        assertThat(body.get("rawPoints")).isEqualTo(16.0);
        assertThat(body.get("maxPoints")).isEqualTo(20.0);

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertThat(mail.getValue().getTo()).containsExactly("bob@etu.kilasy.test");
        assertThat(mail.getValue().getSubject()).isEqualTo("Kilasy : nouvelle note pour Tri à bulles");
        assertThat(mail.getValue().getText())
                .contains("Bonjour Bob,")
                .contains("Ta note pour « Tri à bulles » est disponible : 14.4/20.")
                .contains("Une pénalité de retard de 10 % a été appliquée (1 jour(s) de retard).")
                .contains("Commentaire de l'enseignant : Bon travail.");

        verify(smsSender).send("+261 34 00 000 02",
                "Votre note pour « Tri à bulles » est disponible : 14,4/20.");
    }

    @Test
    void grade_onTimeSubmission_hasNoPenalty() {
        Map<String, Object> row = submissionRow();
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 10, 23, 30)));
        givenSubmission(row);

        ResponseEntity<?> response = controller.grade(2L,
                Map.<String, Object>of("points", 16, "feedback", "Bien."));

        Map<String, Object> body = body(response);
        assertThat(body.get("grade")).isEqualTo(16.0);
        assertThat(body.get("late")).isEqualTo(false);
        assertThat(body.get("lateDays")).isEqualTo(0L);

        ArgumentCaptor<SimpleMailMessage> mail = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mail.capture());
        assertThat(mail.getValue().getText()).doesNotContain("pénalité");
    }

    @Test
    void grade_smsFailure_stillReturnsThePublishedGrade() {
        givenSubmission(submissionRow());
        doThrow(new IllegalStateException("Panne simulée"))
                .when(smsSender).send(anyString(), anyString());

        ResponseEntity<?> response = controller.grade(2L, Map.<String, Object>of("points", 16));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        Map<String, Object> body = body(response);
        assertThat(body.get("grade")).isEqualTo(14.4);
        assertThat(body.get("smsSent")).isEqualTo(false);
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void grade_emailFailure_currentlyPropagates() {
        givenSubmission(submissionRow());
        doThrow(new MailSendException("SMTP indisponible"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> controller.grade(2L, Map.<String, Object>of("points", 16)))
                .isInstanceOf(MailSendException.class);
        verifyNoInteractions(smsSender);
    }

    @Test
    void grade_withoutPoints_returnsBadRequest() {
        ResponseEntity<?> response = controller.grade(2L, Map.<String, Object>of());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(jdbcTemplate, mailSender, smsSender);
    }

    @Test
    void grade_withPointsAboveTheScale_returnsBadRequestAndSavesNothing() {
        givenSubmission(submissionRow());

        ResponseEntity<?> response = controller.grade(2L, Map.<String, Object>of("points", 21));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
        verifyNoInteractions(mailSender, smsSender);
    }

    @Test
    void grade_unknownSubmission_returnsNotFound() {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());

        ResponseEntity<?> response = controller.grade(99L, Map.<String, Object>of("points", 16));

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        verifyNoInteractions(mailSender, smsSender);
    }

    @Test
    void grade_withoutPhone_doesNotSendSms() {
        Map<String, Object> row = submissionRow();
        row.put("phone", null);
        givenSubmission(row);

        ResponseEntity<?> response = controller.grade(2L, Map.<String, Object>of("points", 16));

        Map<String, Object> body = body(response);
        assertThat(body.get("smsSent")).isEqualTo(false);
        verifyNoInteractions(smsSender);
        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    private void givenSubmission(Map<String, Object> row) {
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(row));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> body(ResponseEntity<?> response) {
        return (Map<String, Object>) response.getBody();
    }

    private Map<String, Object> submissionRow() {
        Map<String, Object> row = new HashMap<>();
        row.put("id", 2L);
        row.put("exercise_id", 1L);
        row.put("student_id", 2L);
        row.put("title", "Tri à bulles");
        row.put("deadline", Date.valueOf(LocalDate.of(2026, 11, 10)));
        row.put("max_points", new BigDecimal("20"));
        row.put("submitted_at", Timestamp.valueOf(LocalDateTime.of(2026, 11, 11, 2, 0)));
        row.put("full_name", "Bob Martin");
        row.put("email", "bob@etu.kilasy.test");
        row.put("phone", "+261 34 00 000 02");
        return row;
    }
}
