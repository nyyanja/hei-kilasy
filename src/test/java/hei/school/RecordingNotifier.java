package hei.school;

import java.util.ArrayList;
import java.util.List;

/**
 * Test double that records every published grade.
 */
class RecordingNotifier implements GradeNotifier {

    private final List<Student> students = new ArrayList<>();
    private final List<Grade> grades = new ArrayList<>();

    @Override
    public void gradePublished(Student student, Grade grade) {
        students.add(student);
        grades.add(grade);
    }

    List<Student> students() {
        return students;
    }

    List<Grade> grades() {
        return grades;
    }
}
