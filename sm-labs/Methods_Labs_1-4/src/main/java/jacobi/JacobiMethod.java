package jacobi;

import common.IterationResult;
import common.IterationSystem;
import common.LinearAlgebra;

import java.util.ArrayList;
import java.util.List;

public class JacobiMethod {
    public static IterationResult solve(double[][] a, double[] b, double epsilon, int limit) {
        IterationSystem.validateSettings(epsilon, limit);
        IterationSystem system = IterationSystem.from(a, b);
        double[][] B = system.coefficients();
        double[] c = system.constant();

        double[] rowSums = LinearAlgebra.rowSums(B);
        if (!(LinearAlgebra.norm(rowSums) < 1)) {
            throw new ArithmeticException("Достаточное условие сходимости Якоби не выполнено");
        }

        double[] old = b.clone(); // x^(0) = b
        List<IterationResult.Step> history = new ArrayList<>();
        for (int k = 1; k <= limit; k++) {
            double[] next = new double[b.length];
            for (int i = 0; i < b.length; i++) {
                double value = c[i];
                for (int j = 0; j < b.length; j++) {
                    if (j != i) {
                        value += B[i][j] * old[j];
                    }
                }
                next[i] = value;
            }
            double delta = LinearAlgebra.distance(next, old);
            if (!Double.isFinite(delta)) {
                throw new ArithmeticException("Переполнение при итерациях Якоби");
            }
            history.add(new IterationResult.Step(next, delta));
            if (delta <= epsilon) {
                return new IterationResult(system, rowSums, List.copyOf(history));
            }
            old = next;
        }
        throw new ArithmeticException("Якоби: критерий остановки не достигнут за " + limit + " итераций");
    }
}
