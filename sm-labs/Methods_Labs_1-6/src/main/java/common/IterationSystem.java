package common;

public record IterationSystem(double[][] coefficients, double[] constant) {
    // Ax = b  ->  x = Bx + c
    public static IterationSystem from(double[][] a, double[] b) {
        LinearAlgebra.validate(a, b);
        int n = b.length;
        double[][] B = new double[n][n];
        double[] c = new double[n];

        for (int i = 0; i < n; i++) {
            if (a[i][i] == 0) {
                throw new ArithmeticException("Нулевой диагональный элемент в строке " + (i + 1));
            }
            c[i] = b[i] / a[i][i];
            for (int j = 0; j < n; j++) {
                if (j != i) {
                    B[i][j] = -a[i][j] / a[i][i];
                }
            }
        }
        LinearAlgebra.validate(B, c);
        return new IterationSystem(B, c);
    }

    public static void validateSettings(double epsilon, int limit) {
        if (!Double.isFinite(epsilon) || epsilon <= 0 || limit < 1) {
            throw new IllegalArgumentException("Точность и предел итераций должны быть положительными");
        }
    }
}
