package hei.school;

/**
 * Thrown when the points entered by the teacher are outside the exercise scale.
 */
public class InvalidPointsException extends RuntimeException {

    private final double maxPoints;

    public InvalidPointsException(double maxPoints) {
        this.maxPoints = maxPoints;
    }

    public double maxPoints() {
        return maxPoints;
    }
}
