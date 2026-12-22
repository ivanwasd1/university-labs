package eigen;

public final class EigenMath {
    private EigenMath() {}

    // Скалярные произведения столбцов A. Отражение сохраняет точную симметрию.
    public static double[][] gram(double[][] a) {
        int n = a[0].length;
        double[][] c = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i; j < n; j++) {
                double sum = 0;
                for (double[] row : a) {
                    sum += row[i] * row[j];
                }
                c[i][j] = c[j][i] = sum;
            }
        }
        return c;
    }

    static void check(double[][] c, double eps, int limit) {
        if (c == null || c.length == 0 || !(eps > 0) || !Double.isFinite(eps) || limit < 1) {
            throw new IllegalArgumentException("Проверьте размер, точность и предел шагов");
        }
        for (int i = 0; i < c.length; i++) {
            if (c[i] == null || c[i].length != c.length) {
                throw new IllegalArgumentException("Ожидается квадратная матрица");
            }
            for (int j = 0; j <= i; j++) {
                if (!Double.isFinite(c[i][j]) || c[i][j] != c[j][i]) {
                    throw new IllegalArgumentException("Нужна симметричная матрица с конечными элементами");
                }
            }
        }
    }

    public static double dot(double[] x, double[] y) {
        double sum = 0;
        for (int i = 0; i < x.length; i++) {
            sum += x[i] * y[i];
        }
        return sum;
    }

    public static double norm2(double[] v) {
        return Math.sqrt(dot(v, v));
    }

    public static double[] multiply(double[][] c, double[] v) {
        double[] y = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            y[i] = dot(c[i], v);
        }
        return y;
    }

    public static double[] residual(double[] cv, double lambda, double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            r[i] = cv[i] - lambda * v[i];
        }
        return r;
    }

    public static double[] column(double[][] v, int j) {
        double[] result = new double[v.length];
        for (int i = 0; i < v.length; i++) {
            result[i] = v[i][j];
        }
        return result;
    }

    public static double orthogonalityError(double[][] v) {
        double[][] g = gram(v);
        double sum = 0;
        for (int i = 0; i < g.length; i++) {
            g[i][i] -= 1;
            sum += dot(g[i], g[i]);
        }
        return Math.sqrt(sum);
    }
}
