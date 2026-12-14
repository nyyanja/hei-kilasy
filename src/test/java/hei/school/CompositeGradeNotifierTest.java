package hei.school;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CompositeGradeNotifierTest {

    private static final Student BOB = new Student(2L, "STD24002", "Bob Martin",
            "bob@etu.kilasy.test", "+261 34 00 000 02", "L3-A");
    private static final Grade GRADE = new Grade(2L, "Tri à bulles", new BigDecimal("14.4"),
            new BigDecimal("16"), new BigDecimal("20"), true, 1L, null);

    @Test
    void gradePublished_oneChannelFails_otherChannelsStillRun() {
        List<String> delivered = new ArrayList<>();
        GradeNotifier failing = (student, grade) -> {
            throw new IllegalStateException("email indisponible");
        };
        GradeNotifier recording = (student, grade) -> delivered.add("sms");

        new CompositeGradeNotifier(List.of(failing, recording)).gradePublished(BOB, GRADE);

        assertThat(delivered).containsExactly("sms");
    }
}
