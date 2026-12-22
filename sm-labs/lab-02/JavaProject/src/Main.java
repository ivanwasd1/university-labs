import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class Main {
    public record SystemData(double[][] a, double[] b) {}

    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--test")) {
            SelfTest.run();
            return;
        }

        try {
            SystemData data = variant12();
            Path output = null;
            for (int i = 0; i < args.length; i += 2) {
                String option = args[i];
                if (i + 1 == args.length) {
                    throw new IllegalArgumentException("Не задано значение " + option);
                }
                String value = args[i + 1];
                switch (option) {
                    case "--input" -> data = parse(Files.readString(Path.of(value), StandardCharsets.UTF_8));
                    case "--out" -> output = Path.of(value);
                    default -> throw new IllegalArgumentException("Неизвестный параметр " + option);
                }
            }

            String result = calculate(data);
            System.out.print(result);
            if (output != null) {
                Files.createDirectories(output);
                Files.writeString(output.resolve("results.txt"), result, StandardCharsets.UTF_8);
            }
        } catch (IOException | IllegalArgumentException | ArithmeticException e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    public static SystemData variant12() {
        double[][] a = {
                {0.5757, -0.0758, 0.0152, 0.0303, 0.1061},
                {0.0788, 0.9014, 0.0000, -0.0606, 0.0606},
                {0.0455, 0.0000, 0.7242, -0.2121, 0.1212},
                {-0.0909, 0.1909, 0.0000, 0.7121, -0.0303},
                {0.3788, 0.0000, 0.1364, 0.0152, 0.8484}
        };
        double[] b = {3.5148, 3.8542, -4.9056, 2.3240, 0.1818};
        return new SystemData(a, b);
    }

    public static SystemData parse(String text) {
        try (Scanner scanner = new Scanner(text)) {
            if (!scanner.hasNextInt()) throw new IllegalArgumentException("Ожидался порядок системы");
            int n = scanner.nextInt();
            if (n < 1 || n > 100) throw new IllegalArgumentException("Порядок системы должен быть от 1 до 100");
            double[][] a = new double[n][n];
            double[] b = new double[n];
            for (int i = 0; i < n; i++) {
                for (int j = 0; j <= n; j++) {
                    if (!scanner.hasNext()) throw new IllegalArgumentException("Недостаточно коэффициентов");
                    double value;
                    try { value = Double.parseDouble(scanner.next().replace(',', '.')); }
                    catch (NumberFormatException e) { throw new IllegalArgumentException("Нечисловой коэффициент"); }
                    if (j == n) b[i] = value; else a[i][j] = value;
                }
            }
            if (scanner.hasNext()) throw new IllegalArgumentException("Лишние данные после матрицы");
            LinearAlgebra.validate(a, b);
            return new SystemData(a, b);
        }
    }

    private static String calculate(SystemData data) {
        StringBuilder text = new StringBuilder("СЛАУ. Пункт а). Метод Гаусса без перестановок строк\n");
        GaussMethod.Result gauss = null;
        try {
            gauss = GaussMethod.solve(data.a(), data.b());
        } catch (ArithmeticException e) {
            text.append(e.getMessage()).append('\n');
        }
        if (gauss != null) {
            printSolution(text, data, gauss.x(), gauss.determinant(), gauss.upper(),
                    gauss.rhs(), gauss.inverse());
        }

        RotationMethod.Result rotations = RotationMethod.solve(data.a(), data.b());
        text.append('\n').append("СЛАУ. Метод вращений Гивенса\n");
        printSolution(text, data, rotations.x(), rotations.determinant(), rotations.upper(),
                rotations.rhs(), rotations.inverse());
        printRotationSteps(text, data.a().length, rotations.steps());
        if (gauss != null) {
            text.append('\n').append("Сравнение прямых методов\n");
            text.append("||x_Г − x_В||∞ = ").append(LinearAlgebra.distance(gauss.x(), rotations.x())).append('\n');
            printCosts(text, data.a().length, rotations.steps());
        }
        return text.toString();
    }

    private static void printSolution(StringBuilder text, SystemData data, double[] x,
                                      double determinant, double[][] upper,
                                      double[][] rhs, double[][] inverse) {
        double[][] a = data.a();
        double[][] matrixResidual = LinearAlgebra.inverseResidual(inverse, a);
        double normA = LinearAlgebra.norm(a);
        double normInverse = LinearAlgebra.norm(inverse);
        double condition = normA * normInverse;
        double normR = LinearAlgebra.norm(matrixResidual);
        if (!Double.isFinite(condition) || !Double.isFinite(normR)) {
            throw new ArithmeticException("Переполнение при проверке матрицы");
        }

        text.append("x = ").append(Arrays.toString(x)).append('\n');
        text.append("det A = ").append(determinant).append('\n');
        text.append("||A||∞ = ").append(normA).append('\n');
        text.append("||Y||∞ = ").append(normInverse).append('\n');
        text.append("ν∞(A) = ").append(condition).append('\n');
        text.append("||R||∞ = ").append(normR).append('\n');
        text.append("max |Rij| = ").append(LinearAlgebra.maxElement(matrixResidual)).append('\n');

        printMatrix(text, "Верхнетреугольная матрица U", upper, "%14.9f  ");
        printMatrix(text, "Преобразованные правые части [c | F]", rhs, "%14.9f  ");
        printMatrix(text, "Вычисленная обратная матрица Y", inverse, "%15.10f  ");
        printMatrix(text, "Матрица невязки R = E − YA", matrixResidual, "%17.10e  ");
        text.append("Суммы модулей строк R: ").append(Arrays.toString(LinearAlgebra.rowSums(matrixResidual))).append('\n');
        double[] residual = LinearAlgebra.solutionResidual(a, x, data.b());
        text.append("r = Ax − b = ").append(Arrays.toString(residual)).append('\n');
        text.append("||r||∞ = ").append(LinearAlgebra.norm(residual)).append('\n');
    }

    private static void printRotationSteps(StringBuilder text, int n, List<RotationMethod.Step> steps) {
        text.append('\n').append("Прямой ход. Изменённые строки [A | b] после каждого вращения\n");
        for (int i = 0; i < steps.size(); i++) {
            RotationMethod.Step step = steps.get(i);
            text.append(String.format(Locale.ROOT,
                    "%2d. Строки %d, %d. Обнуляем a[%d,%d]. p=%.9f q=%.9f h=%.9f C=%.9f S=%.9f%n",
                    i + 1, step.column() + 1, step.row() + 1, step.row() + 1, step.column() + 1,
                    step.upperEntry(), step.lowerEntry(), step.radius(), step.cosine(), step.sine()));
            printRow(text, step.upperRow(), n + 1, "%14.9f  ");
            printRow(text, step.lowerRow(), n + 1, "%14.9f  ");
        }
    }

    private static void printCosts(StringBuilder text, int n, List<RotationMethod.Step> steps) {
        int targets = n * (n - 1) / 2;
        int trailing = n * (n - 1) * (2 * n - 1) / 6;
        for (int rhsCount : new int[]{1, n + 1}) {
            int back = rhsCount * (2 * targets + 2 * n);
            int gauss = 2 * (trailing + targets * rhsCount) + targets + back;
            int rotations = back;
            for (RotationMethod.Step step : steps) {
                rotations += 6 * (n - 1 - step.column() + rhsCount) + 2;
            }
            text.append(String.format(Locale.ROOT,
                    "Правых частей: %d. Гаусс: %d операций. Гивенс: %d операций и %d hypot.%n",
                    rhsCount, gauss, rotations, steps.size()));
        }
    }

    private static void printMatrix(StringBuilder text, String title, double[][] matrix, String format) {
        text.append('\n').append(title).append('\n');
        for (double[] row : matrix) {
            printRow(text, row, row.length, format);
        }
    }

    private static void printRow(StringBuilder text, double[] row, int size, String format) {
        for (int j = 0; j < size; j++) {
            text.append(String.format(Locale.ROOT, format, row[j]));
        }
        text.append('\n');
    }
}
