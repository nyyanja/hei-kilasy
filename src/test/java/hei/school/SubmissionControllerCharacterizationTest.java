package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Characterization tests for the HTTP contract of the grading endpoint.
 */
@ExtendWith(MockitoExtension.class)
class SubmissionControllerCharacterizationTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private GradingService gradingService;

    @Mock
    private SubmissionDetailsQuery submissionDetails;

    @InjectMocks
    private SubmissionController controller;

    @Test
    void grade_withoutPoints_returnsBadRequest() {
        ResponseEntity<?> response = controller.grade(2L, Map.of());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        verifyNoInteractions(gradingService, jdbcTemplate);
    }

    @Test
    void grade_delegatesToGradingServiceAndReturnsItsResult() {
        GradeResult result = new GradeResult(2L, 16.0, 20.0, 14.4, true, 1L, "Bon travail.");
        when(gradingService.grade(2L, 16, "Bon travail.")).thenReturn(result);

        ResponseEntity<?> response = controller.grade(2L,
                Map.of("points", 16, "feedback", "Bon travail."));

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isEqualTo(result);
    }

    @Test
    void grade_unknownSubmission_returnsNotFound() {
        when(gradingService.grade(99L, 16, null)).thenThrow(new SubmissionNotFoundException());

        ResponseEntity<?> response = controller.grade(99L, Map.of("points", 16));

        assertThat(response.getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void grade_pointsAboveTheScale_returnsBadRequest() {
        when(gradingService.grade(2L, 21, null)).thenThrow(new InvalidPointsException(20.0));

        ResponseEntity<?> response = controller.grade(2L, Map.of("points", 21));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
    }
}
