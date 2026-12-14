package hei.school;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Component;

/**
 * Grade transcript of a student.
 */
@Component
public class GradeReport {

    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int TIME_USED_DECIMALS = 1;
    private static final int AVERAGE_DECIMALS = 2;

    private final StudentSubmissions studentSubmissions;

    public GradeReport(StudentSubmissions studentSubmissions) {
        this.studentSubmissions = studentSubmissions;
    }

    public Optional<Transcript> build(long studentId) {
        Optional<Student> student = studentSubmissions.findStudent(studentId);
        if (student.isEmpty()) {
            return Optional.empty();
        }

        List<TranscriptLine> exerciseLines = new ArrayList<>();
        BigDecimal totalGrades = BigDecimal.ZERO;
        int gradedCount = 0;
        for (StudentSubmissionRow row : studentSubmissions.findByStudent(studentId)) {
            LocalDateTime submittedAt = row.submittedAt();
            Long timeUsedSeconds = null;
            BigDecimal timeUsedMinutes = null;
            Boolean late = null;
            Long lateDays = null;
            String status;
            BigDecimal grade = null;
            String feedback = null;

            if (row.submissionId() == null) {
                status = row.deadline() != null && row.deadline().isBefore(LocalDate.now())
                        ? "NON RENDU" : "À RENDRE";
            } else {
                if (row.durationMinutes() != null && row.startedAt() != null) {
                    timeUsedSeconds = Math.max(0L, Duration.between(row.startedAt(), submittedAt).getSeconds());
                    timeUsedMinutes = BigDecimal.valueOf(timeUsedSeconds)
                            .divide(BigDecimal.valueOf(SECONDS_PER_MINUTE), TIME_USED_DECIMALS, RoundingMode.HALF_UP);
                }
                late = GradeCalculator.isLate(row.deadline(), submittedAt);
                lateDays = GradeCalculator.lateDays(row.deadline(), submittedAt);
                if (row.rawPoints() == null) {
                    status = "EN ATTENTE DE CORRECTION";
                } else {
                    grade = GradeCalculator.gradeOutOf20(
                            row.rawPoints(), row.maxPoints(), row.deadline(), submittedAt);
                    status = "CORRIGÉ";
                    feedback = row.feedback();
                    totalGrades = totalGrades.add(grade);
                    gradedCount++;
                }
            }

            exerciseLines.add(new TranscriptLine(row.title(), row.deadline(), row.durationMinutes(),
                    row.startedAt(), submittedAt, timeUsedSeconds, timeUsedMinutes,
                    late, lateDays, status, grade, feedback));
        }

        BigDecimal average = gradedCount == 0 ? null
                : totalGrades.divide(new BigDecimal(gradedCount), AVERAGE_DECIMALS, RoundingMode.HALF_UP);
        Student studentInfo = student.get();
        return Optional.of(new Transcript(
                studentInfo.reference(),
                studentInfo.fullName(),
                studentInfo.email(),
                studentInfo.cohort(),
                exerciseLines,
                average));
    }
}
