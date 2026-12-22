package eigen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static eigen.EigenMath.*;

public final class PowerMethod {
    public record Step(int k, double[] vector, double lambda, double[] residual) {}

    // Для C = AᵀA ищем доминирующую пару. Нулевой шаг — проверка начального вектора.
    public static List<Step> solve(double[][] c, double eps, int limit) {
        check(c, eps, limit);
        List<Step> history = new ArrayList<>();
        double[] v = new double[c.length];
        Arrays.fill(v, 1.0 / Math.sqrt(c.length));

        for (int k = 0; k <= limit; k++) {
            double[] y = multiply(c, v);
            double lambda = dot(v, y) / dot(v, v);
            double[] r = residual(y, lambda, v);
            history.add(new Step(k, v, lambda, r));
            if (norm2(r) <= eps) {
                return history;
            }
            double length = norm2(y);
            if (length == 0 || !Double.isFinite(length)) {
                throw new ArithmeticException("Невозможно нормировать Cv");
            }
            for (int i = 0; i < y.length; i++) {
                y[i] /= length;
            }
            v = y;
        }
        throw new ArithmeticException("Степенной метод исчерпал лимит итераций");
    }
}
