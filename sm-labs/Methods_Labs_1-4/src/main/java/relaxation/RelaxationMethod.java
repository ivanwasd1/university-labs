package relaxation;

import common.IterationResult;
import common.IterationSystem;
import common.LinearAlgebra;

import java.util.ArrayList;
import java.util.List;

public class RelaxationMethod {
    // Рекуррентная оценка нормы оператора одной итерации SOR.
    private static double[] convergenceBounds(double[][] B, double omega) {
        double[] beta = new double[B.length];
        for (int i = 0; i < B.length; i++) {
            double lower = 0, upper = 0;
            for (int j = 0; j < i; j++) {
                lower += Math.abs(B[i][j]) * beta[j];
            }
            for (int j = i + 1; j < B.length; j++) {
                upper += Math.abs(B[i][j]);
            }
            beta[i] = Math.abs(1 - omega) + omega * (lower + upper);
        }
        return beta;
    }

    public static IterationResult solve(double[][] a, double[] b, double omega,
                                        double epsilon, int limit) {
        IterationSystem.validateSettings(epsilon, limit);
        if (!Double.isFinite(omega) || omega < 1 || omega >= 2) {
            throw new IllegalArgumentException("Для верхней релаксации нужно 1 < ω < 2 (ω = 1 — Зейдель)");
        }
        IterationSystem system = IterationSystem.from(a, b);
        double[][] B = system.coefficients();
        double[] c = system.constant();
        double[] beta = convergenceBounds(B, omega);
        if (!(LinearAlgebra.norm(beta) < 1)) {
            throw new ArithmeticException("Достаточное условие сходимости SOR не выполнено");
        }

        double oldWeight = 1 - omega;
        double[] old = b.clone(); // x^(0) = b
        List<IterationResult.Step> history = new ArrayList<>();
        for (int k = 1; k <= limit; k++) {
            double[] next = new double[b.length];
            for (int i = 0; i < b.length; i++) {
                double candidate = c[i];
                for (int j = 0; j < i; j++) {
                    candidate += B[i][j] * next[j];
                }
                for (int j = i + 1; j < b.length; j++) {
                    candidate += B[i][j] * old[j];
                }
                next[i] = oldWeight * old[i] + omega * candidate;
            }
            double delta = LinearAlgebra.distance(next, old);
            if (!Double.isFinite(delta)) {
                throw new ArithmeticException("Переполнение при итерациях SOR");
            }
            history.add(new IterationResult.Step(next, delta));
            if (delta <= epsilon) {
                return new IterationResult(system, beta, List.copyOf(history));
            }
            old = next;
        }
        throw new ArithmeticException("SOR: критерий остановки не достигнут за " + limit + " итераций");
    }
}
