package hei.school;

import java.time.LocalDate;

/**
 * Response returned after creating an exercise.
 */
public record ExerciseCreated(
        Long id,
        String title,
        double maxPoints,
        LocalDate deadline,
        Integer durationMinutes) {
}
