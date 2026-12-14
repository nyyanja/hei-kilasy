package hei.school;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Publishes a grade through all configured notification channels.
 *
 * <p>A failing channel is logged and does not prevent the other channels from
 * running, nor does it fail the grading request.
 */
public class CompositeGradeNotifier implements GradeNotifier {

    private static final Logger LOGGER = LoggerFactory.getLogger(CompositeGradeNotifier.class);

    private final List<GradeNotifier> channels;

    public CompositeGradeNotifier(List<GradeNotifier> channels) {
        this.channels = List.copyOf(channels);
    }

    @Override
    public void gradePublished(Student student, Grade grade) {
        for (GradeNotifier channel : channels) {
            try {
                channel.gradePublished(student, grade);
            } catch (RuntimeException ex) {
                LOGGER.warn("Échec de la notification {} pour la note {}",
                        channel.getClass().getSimpleName(), grade.submissionId(), ex);
            }
        }
    }
}
