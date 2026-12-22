package eigen;

import common.LinearAlgebra;

import java.util.ArrayList;
import java.util.List;

public final class JacobiEigenMethod {
    public record Step(int p, int q, double pivot, double cos, double sin, double offAfter) {}
    public record Result(double[] values, double[][] vectors, List<Step> steps, double initialOff) {}

    // Норма Фробениуса внедиагональной части.
    private static double off(double[][] d) {
        double sum = 0;
        for (int i = 0; i < d.length; i++) {
            for (int j = i + 1; j < d.length; j++) {
                sum += d[i][j] * d[i][j];
            }
        }
        return Math.sqrt(2 * sum);
    }

    // D ← JᵀDJ, V ← VJ. Блок J в позициях p, q равен [[c,s],[-s,c]].
    private static Step rotate(double[][] d, double[][] v) {
        int p = 0;
        int q = 1;
        for (int i = 0; i < d.length; i++) {
            for (int j = i + 1; j < d.length; j++) {
                if (Math.abs(d[i][j]) > Math.abs(d[p][q])) {
                    p = i;
                    q = j;
                }
            }
        }

        double b = d[p][q];
        double tau = (d[q][q] - d[p][p]) / (2 * b);
        double t = Math.copySign(1.0, tau) / (Math.abs(tau) + Math.hypot(1, tau));
        double c = 1 / Math.sqrt(1 + t * t);
        double s = t * c;

        d[p][p] -= t * b;
        d[q][q] += t * b;
        d[p][q] = d[q][p] = 0;
        for (int i = 0; i < d.length; i++) {
            if (i != p && i != q) {
                double x = d[i][p];
                double y = d[i][q];
                d[i][p] = d[p][i] = c * x - s * y;
                d[i][q] = d[q][i] = s * x + c * y;
            }
            double x = v[i][p];
            double y = v[i][q];
            v[i][p] = c * x - s * y;
            v[i][q] = s * x + c * y;
        }
        return new Step(p, q, b, c, s, off(d));
    }

    public static Result solve(double[][] matrix, double eps, int limit) {
        EigenMath.check(matrix, eps, limit);
        int n = matrix.length;
        double[][] d = LinearAlgebra.copy(matrix);
        double[][] v = LinearAlgebra.identity(n);
        List<Step> steps = new ArrayList<>();
        double initial = off(d);
        double current = initial;
        while (current > eps) {
            if (steps.size() >= limit) {
                throw new ArithmeticException("Метод Якоби исчерпал лимит вращений");
            }
            Step step = rotate(d, v);
            steps.add(step);
            current = step.offAfter();
            if (!Double.isFinite(current)) {
                throw new ArithmeticException("Переполнение при вращении");
            }
        }
        double[] values = new double[n];
        for (int i = 0; i < n; i++) {
            values[i] = d[i][i];
        }
        orderPairs(values, v);
        return new Result(values, v, steps, initial);
    }

    // При перестановке чисел переставляем и соответствующие столбцы.
    private static void orderPairs(double[] values, double[][] v) {
        for (int i = 0; i < values.length; i++) {
            int best = i;
            for (int j = i + 1; j < values.length; j++) {
                if (values[j] > values[best]) {
                    best = j;
                }
            }
            double tmp = values[i];
            values[i] = values[best];
            values[best] = tmp;
            int largest = 0;
            for (int k = 0; k < v.length; k++) {
                double x = v[k][i];
                v[k][i] = v[k][best];
                v[k][best] = x;
                if (Math.abs(v[k][i]) > Math.abs(v[largest][i])) {
                    largest = k;
                }
            }
            if (v[largest][i] < 0) {
                for (double[] row : v) {
                    row[i] = -row[i];
                }
            }
        }
    }
}
