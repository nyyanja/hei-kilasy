package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GradingServiceTest {

    @Mock
    private SubmissionRepository submissionRepository;

    @Test
    void grade_lateSubmission_appliesPenaltyAndPublishesTheGrade() {
        RecordingNotifier notifier = new RecordingNotifier();
        GradingService service = new GradingService(submissionRepository, notifier);
        when(submissionRepository.findForGrading(2L))
                .thenReturn(Optional.of(submission(LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("20"))));

        GradeResult result = service.grade(2L, 16, "Bon travail.");

        assertThat(result.grade()).isEqualTo(14.4);
        assertThat(result.late()).isTrue();
        assertThat(result.lateDays()).isEqualTo(1L);
        assertThat(result.rawPoints()).isEqualTo(16.0);
        assertThat(result.maxPoints()).isEqualTo(20.0);
        verify(submissionRepository).saveGrade(2L, new BigDecimal("16.0"), "Bon travail.");
        assertThat(notifier.grades()).hasSize(1);
        assertThat(notifier.grades().get(0).value()).isEqualTo(new BigDecimal("14.4"));
        assertThat(notifier.grades().get(0).exerciseTitle()).isEqualTo("Tri à bulles");
        assertThat(notifier.students().get(0).email()).isEqualTo("bob@etu.kilasy.test");
    }

    @Test
    void grade_onTimeSubmission_hasNoPenalty() {
        RecordingNotifier notifier = new RecordingNotifier();
        GradingService service = new GradingService(submissionRepository, notifier);
        when(submissionRepository.findForGrading(2L))
                .thenReturn(Optional.of(submission(LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 10, 23, 30), new BigDecimal("20"))));

        GradeResult result = service.grade(2L, 16, null);

        assertThat(result.grade()).isEqualTo(16.0);
        assertThat(result.late()).isFalse();
        assertThat(result.lateDays()).isZero();
        assertThat(notifier.grades().get(0).late()).isFalse();
    }

    @Test
    void grade_convertsPointsFromTheExerciseScale() {
        RecordingNotifier notifier = new RecordingNotifier();
        GradingService service = new GradingService(submissionRepository, notifier);
        when(submissionRepository.findForGrading(7L))
                .thenReturn(Optional.of(submission(LocalDate.of(2026, 11, 14),
                        LocalDateTime.of(2026, 11, 14, 10, 0), new BigDecimal("10"))));

        GradeResult result = service.grade(7L, 8.5, null);

        assertThat(result.grade()).isEqualTo(17.0);
        assertThat(result.maxPoints()).isEqualTo(10.0);
    }

    @Test
    void grade_unknownSubmission_throwsWithoutSideEffects() {
        when(submissionRepository.findForGrading(99L)).thenReturn(Optional.empty());
        GradingService service = new GradingService(submissionRepository, new RecordingNotifier());

        assertThatThrownBy(() -> service.grade(99L, 16, null))
                .isInstanceOf(SubmissionNotFoundException.class);
        verify(submissionRepository, never()).saveGrade(anyLong(), any(), anyString());
    }

    @Test
    void grade_pointsOutsideTheScale_throwsWithoutSavingOrNotifying() {
        RecordingNotifier notifier = new RecordingNotifier();
        GradingService service = new GradingService(submissionRepository, notifier);
        when(submissionRepository.findForGrading(2L))
                .thenReturn(Optional.of(submission(LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("20"))));

        assertThatThrownBy(() -> service.grade(2L, 21, null))
                .isInstanceOf(InvalidPointsException.class);
        verify(submissionRepository, never()).saveGrade(anyLong(), any(), anyString());
        assertThat(notifier.grades()).isEmpty();
    }

    @Test
    void grade_notifierFailure_doesNotFailTheGradingRequest() {
        GradingService service = new GradingService(submissionRepository,
                (student, grade) -> {
                    throw new IllegalStateException("notification indisponible");
                });
        when(submissionRepository.findForGrading(2L))
                .thenReturn(Optional.of(submission(LocalDate.of(2026, 11, 10),
                        LocalDateTime.of(2026, 11, 11, 2, 0), new BigDecimal("20"))));

        GradeResult result = service.grade(2L, 16, null);

        assertThat(result.grade()).isEqualTo(14.4);
        verify(submissionRepository).saveGrade(2L, new BigDecimal("16.0"), null);
    }

    private SubmissionToGrade submission(LocalDate deadline, LocalDateTime submittedAt, BigDecimal maxPoints) {
        Student student = new Student(2L, "STD24002", "Bob Martin", "bob@etu.kilasy.test",
                "+261 34 00 000 02", "L3-A");
        return new SubmissionToGrade(2L, student, "Tri à bulles", maxPoints, deadline, submittedAt);
    }
}
