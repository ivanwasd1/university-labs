package rotations;

import common.LinearAlgebra;

import java.util.ArrayList;
import java.util.List;

public class RotationMethod {
    public record Step(int column, int row, double upperEntry, double lowerEntry,
                       double radius, double cosine, double sine,
                       double[] upperRow, double[] lowerRow) {}

    public record Result(double[][] upper, double[][] rhs, double[] x,
                         double[][] inverse, double determinant, List<Step> steps) {}

    public static Result solve(double[][] matrix, double[] b) {
        LinearAlgebra.validate(matrix, b);
        int n = matrix.length;
        double[][] augmented = new double[n][2 * n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(matrix[i], 0, augmented[i], 0, n);
            augmented[i][n] = b[i];
            augmented[i][n + 1 + i] = 1;
        }

        List<Step> steps = new ArrayList<>();
        for (int k = 0; k < n - 1; k++) {
            for (int i = k + 1; i < n; i++) {
                double lowerEntry = augmented[i][k];
                if (lowerEntry == 0) continue;

                double upperEntry = augmented[k][k];
                double radius = StrictMath.hypot(upperEntry, lowerEntry);
                if (!Double.isFinite(radius)) {
                    throw new ArithmeticException("Переполнение при вычислении коэффициентов вращения");
                }
                double cosine = upperEntry / radius;
                double sine = lowerEntry / radius;
                augmented[k][k] = radius;
                augmented[i][k] = 0;
                for (int j = k + 1; j < augmented[k].length; j++) {
                    double top = augmented[k][j];
                    double bottom = augmented[i][j];
                    augmented[k][j] = cosine * top + sine * bottom;
                    augmented[i][j] = -sine * top + cosine * bottom;
                }
                steps.add(new Step(k, i, upperEntry, lowerEntry, radius, cosine, sine,
                        augmented[k].clone(), augmented[i].clone()));
            }
        }

        double[][] upper = new double[n][n];
        double[][] rhs = new double[n][n + 1];
        for (int i = 0; i < n; i++) {
            System.arraycopy(augmented[i], 0, upper[i], 0, n);
            System.arraycopy(augmented[i], n, rhs[i], 0, n + 1);
        }

        double[][] solution = backSubstitution(upper, rhs);
        double[] x = new double[n];
        double[][] inverse = new double[n][n];
        double determinant = 1;
        for (int i = 0; i < n; i++) {
            determinant *= upper[i][i];
            x[i] = solution[i][0];
            System.arraycopy(solution[i], 1, inverse[i], 0, n);
        }
        if (!Double.isFinite(determinant) || determinant == 0) {
            throw new ArithmeticException("Определитель вне допустимого диапазона double");
        }
        return new Result(upper, rhs, x, inverse, determinant, steps);
    }

    private static double[][] backSubstitution(double[][] upper, double[][] rhs) {
        int n = upper.length;
        double threshold = 100 * Math.ulp(1.0) * LinearAlgebra.norm(upper);
        double[][] solution = new double[n][n + 1];
        for (int i = n - 1; i >= 0; i--) {
            double diagonal = upper[i][i];
            if (!Double.isFinite(diagonal) || Math.abs(diagonal) <= threshold) {
                throw new ArithmeticException("Нулевой или слишком малый диагональный элемент");
            }
            for (int column = 0; column <= n; column++) {
                double sum = 0;
                for (int j = i + 1; j < n; j++) {
                    sum += upper[i][j] * solution[j][column];
                }
                solution[i][column] = (rhs[i][column] - sum) / diagonal;
                if (!Double.isFinite(solution[i][column])) {
                    throw new ArithmeticException("Переполнение при обратной подстановке");
                }
            }
        }
        return solution;
    }
}
