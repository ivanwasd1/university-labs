package data;

public class Variant12 {
    public static final double EPSILON = 1e-5;
    public static final double OMEGA = 1.025;
    public static final int MAX_ITERATIONS = 10_000;

    public static double[][] matrix() {
        return new double[][]{
                {0.5757, -0.0758, 0.0152, 0.0303, 0.1061},
                {0.0788, 0.9014, 0.0000, -0.0606, 0.0606},
                {0.0455, 0.0000, 0.7242, -0.2121, 0.1212},
                {-0.0909, 0.1909, 0.0000, 0.7121, -0.0303},
                {0.3788, 0.0000, 0.1364, 0.0152, 0.8484}
        };
    }

    public static double[] rightHandSide() {
        return new double[]{3.5148, 3.8542, -4.9056, 2.3240, 0.1818};
    }
}
