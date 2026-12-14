package hei.school;

import java.time.LocalDateTime;

/**
 * Response returned when a student opens a timed exercise.
 */
public record ExerciseStarted(
        long exerciseId,
        long studentId,
        Integer durationMinutes,
        LocalDateTime startedAt,
        LocalDateTime endsAt,
        long remainingSeconds,
        boolean alreadyStarted) {
}
