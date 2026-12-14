package hei.school;

import java.util.List;
import java.util.Optional;

/**
 * Client-specific view of students and their submissions, used by the
 * transcript.
 */
public interface StudentSubmissions {

    Optional<Student> findStudent(long studentId);

    List<StudentSubmissionRow> findByStudent(long studentId);
}
