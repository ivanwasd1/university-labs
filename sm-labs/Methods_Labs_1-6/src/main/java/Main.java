package main.java;

import eigen.EigenMath;
import eigen.JacobiEigenMethod;
import eigen.PowerMethod;
import common.IterationResult;
import common.LinearAlgebra;
import data.Variant12;
import gauss.GaussMethod;
import jacobi.JacobiMethod;
import relaxation.RelaxationMethod;
import rotations.RotationMethod;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

import static data.Variant12.EPSILON;
import static data.Variant12.MAX_ITERATIONS;
import static data.Variant12.OMEGA;

public class Main {
    private static final double[] TRIAL_OMEGAS = {1.0, 1.01, 1.02, 1.025, 1.03, 1.05, 1.10, 1.20, 1.30};

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        double[][] a = Variant12.matrix();
        double[] b = Variant12.rightHandSide();

        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            while (true) {
                printMenu();
                if (!scanner.hasNextLine()) {
                    return;
                }
                String choice = scanner.nextLine().trim();
                if (choice.equals("0")) {
                    System.out.println("Работа завершена.");
                    return;
                }
                try {
                    switch (choice) {
                        case "1" -> runGauss(a, b);
                        case "2" -> runRotations(a, b);
                        case "3" -> runJacobi(a, b);
                        case "4" -> runRelaxation(a, b);
                        case "5" -> runPower(a);
                        case "6" -> runEigenJacobi(a);
                        case "=" -> compareAll(a, b);
                        default -> System.out.println("Некорректный выбор. Введите число от 0 до 6 или знак =.");
                    }
                } catch (IllegalArgumentException | ArithmeticException e) {
                    System.out.println("Ошибка: " + e.getMessage());
                }
            }
        }
    }

    private static void printMenu() {
        System.out.println("\nМЕТОДЫ ВЫЧИСЛЕНИЙ");
        System.out.println("Лабораторные работы №1–6. Вариант СЛАУ-12");
        System.out.println("1 — Метод Гаусса");
        System.out.println("2 — Метод вращений");
        System.out.println("3 — Метод Якоби для СЛАУ");
        System.out.println("4 — Метод верхней релаксации");
        System.out.println("5 — Степенной метод (максимальное собственное значение)");
        System.out.println("6 — Метод вращений Якоби (все собственные пары)");
        System.out.println("= — Сравнение методов 1–4");
        System.out.println("0 — Выход");
        System.out.print("Выберите действие: ");
    }

    private static double[][] eigenInput(String title, double[][] a) {
        System.out.println("\n" + title);
        double[][] c = EigenMath.gram(a);
        printMatrix("Матрица A", a, "%13.4f");
        printMatrix("Симметричная матрица C = AᵀA", c, "%15.8f");
        System.out.printf("Выбранная точность ε = %.1e%n", EPSILON);
        return c;
    }

    private static void runPower(double[][] a) {
        double[][] c = eigenInput("№5. Степенной метод", a);
        var history = PowerMethod.solve(c, EPSILON, MAX_ITERATIONS);
        System.out.println("\nСтарт: равные компоненты, ||v||₂ = 1. Остановка при ||Cv − λv||₂ ≤ ε.");
        System.out.printf("%4s %18s %16s   %s%n", "k", "λ (Рэлей)", "||r||₂", "Компоненты v");
        for (var step : history) {
            System.out.printf("%4d %18.12f %16.8e ", step.k(), step.lambda(), EigenMath.norm2(step.residual()));
            printRow(step.vector(), c.length, "%12.8f");
            System.out.println();
        }
        var last = history.get(history.size() - 1);
        System.out.printf("%nИтераций: %d. Максимальное собственное значение λ ≈ %.14f%n",
                last.k(), last.lambda());
        printVector("Собственный вектор v", last.vector(), "%18.12f");
        printVector("Невязка r = Cv − λv", last.residual(), "%18.10e");
        System.out.printf("||v||₂ = %.12f, ||r||₂ = %.12e%n",
                EigenMath.norm2(last.vector()), EigenMath.norm2(last.residual()));
    }

    private static void runEigenJacobi(double[][] a) {
        double[][] c = eigenInput("№6. Метод вращений Якоби", a);
        var result = JacobiEigenMethod.solve(c, EPSILON, MAX_ITERATIONS);
        double off = result.initialOff();
        System.out.println("\nОстановка: норма Фробениуса внедиагональной части off(D) ≤ ε.");
        System.out.printf("off(C) = %.12e%n", off);
        System.out.printf("%4s %3s %3s %17s %14s %14s %16s%n",
                "k", "p", "q", "d_pq до поворота", "cos", "sin", "off после");
        int k = 0;
        for (var step : result.steps()) {
            off = step.offAfter();
            System.out.printf("%4d %3d %3d %17.9e %14.9f %14.9f %16.8e%n",
                    ++k, step.p() + 1, step.q() + 1, step.pivot(), step.cos(), step.sin(), off);
        }
        System.out.printf("Вращений: %d. Конечная off(D) = %.12e%n", k, off);
        double[][] v = result.vectors();
        printMatrix("Матрица V. Столбцы — собственные векторы в порядке убывания λ", v, "%18.12f");
        System.out.println("\nСобственные пары и невязки r = Cv − λv");
        System.out.printf("%3s %19s %15s %14s%n", "j", "λ_j", "||v_j||₂", "||r_j||₂");
        double trace = 0;
        double sum = 0;
        double product = 1;
        double total = 0;
        double[][] residuals = new double[c.length][];
        for (int j = 0; j < c.length; j++) {
            double[] col = EigenMath.column(v, j);
            double lambda = result.values()[j];
            residuals[j] = EigenMath.residual(EigenMath.multiply(c, col), lambda, col);
            double norm = EigenMath.norm2(residuals[j]);
            System.out.printf("%3d %19.14f %15.12f %14.7e%n", j + 1, lambda, EigenMath.norm2(col), norm);
            trace += c[j][j];
            sum += lambda;
            product *= lambda;
            total += norm * norm;
        }
        printMatrix("Компоненты невязок (строка j соответствует паре j)", residuals, "%17.9e");
        System.out.printf("||CV − VΛ||F = %.12e, ||VᵀV − E||F = %.12e%n",
                Math.sqrt(total), EigenMath.orthogonalityError(v));
        System.out.printf("tr C = %.14f, сумма λ = %.14f, произведение λ = %.14f%n", trace, sum, product);

        var history = PowerMethod.solve(c, EPSILON, MAX_ITERATIONS);
        var power = history.get(history.size() - 1);
        System.out.printf("Сравнение с №5: λ = %.14f, |разность λ| = %.10e, |v₁ᵀv| = %.12f%n",
                power.lambda(), Math.abs(result.values()[0] - power.lambda()),
                Math.abs(EigenMath.dot(EigenMath.column(v, 0), power.vector())));
    }

    private static void printInput(String title, double[][] a, double[] b) {
        System.out.println("\n" + title);
        System.out.println("Исходная расширенная матрица [A | b]");
        for (int i = 0; i < a.length; i++) {
            printRow(a[i], a[i].length, "%11.4f");
            System.out.printf(" | %11.4f%n", b[i]);
        }
    }

    private static void runGauss(double[][] a, double[] b) {
        printInput("Лабораторная №1. Метод Гаусса без выбора главного элемента", a, b);
        GaussMethod.Result result = GaussMethod.solve(a, b);
        printDirect(a, b, result.x(), result.determinant(), result.upper(),
                result.rhs(), result.inverse());
    }

    private static void runRotations(double[][] a, double[] b) {
        printInput("Лабораторная №2. Метод вращений Гивенса", a, b);
        RotationMethod.Result result = RotationMethod.solve(a, b);
        printRotationSteps(a.length, result.steps());
        printDirect(a, b, result.x(), result.determinant(), result.upper(),
                result.rhs(), result.inverse());
    }

    private static void printDirect(double[][] a, double[] b, double[] x, double determinant,
                                    double[][] upper, double[][] rhs, double[][] inverse) {
        printMatrix("Верхнетреугольная матрица U", upper, "%15.9f");
        printMatrix("Преобразованные правые части [c | F]", rhs, "%15.9f");
        printVector("Решение x", x, "%17.12f");
        System.out.printf("det A = %.16g%n", determinant);
        printMatrix("Вычисленная обратная матрица Y ≈ A⁻¹", inverse, "%16.10f");

        double normA = LinearAlgebra.norm(a);
        double normY = LinearAlgebra.norm(inverse);
        double[][] R = LinearAlgebra.inverseResidual(inverse, a);
        System.out.printf("||A||∞ = %.12f%n", normA);
        System.out.printf("||Y||∞ = %.12f%n", normY);
        System.out.printf("ν∞(A) = ||A||∞ · ||A⁻¹||∞ ≈ %.12f%n", normA * normY);
        printMatrix("Матричная невязка R = E − A⁻¹A (вычисляется E − YA)", R, "%18.10e");
        printVector("Суммы модулей по строкам R", LinearAlgebra.rowSums(R), "%18.10e");
        System.out.printf("||R||∞ = %.12e%n", LinearAlgebra.norm(R));
        System.out.printf("max |Rij| = %.12e%n", LinearAlgebra.maxElement(R));
        double normr = printResidual(a, b, x);
        double normR = LinearAlgebra.norm(R);
        String relation = normR < normr ? "<" : normR > normr ? ">" : "=";
        System.out.printf("Для данного расчёта: ||R||∞ %s ||r||∞.%n", relation);
    }

    private static void printRotationSteps(int n, List<RotationMethod.Step> steps) {
        System.out.println("\nПрямой ход. Изменённые строки [A | b] после каждого вращения");
        for (int s = 0; s < steps.size(); s++) {
            var step = steps.get(s);
            System.out.printf("%2d. Строки %d и %d. p=%.9f q=%.9f h=%.9f C=%.9f S=%.9f%n",
                    s + 1, step.column() + 1, step.row() + 1,
                    step.upperEntry(), step.lowerEntry(), step.radius(), step.cosine(), step.sine());
            printRow(step.upperRow(), n + 1, "%15.9f");
            System.out.println();
            printRow(step.lowerRow(), n + 1, "%15.9f");
            System.out.println();
            System.out.printf("    Первый столбец правой части для E: %.9f; %.9f%n",
                    step.upperRow()[n + 1], step.lowerRow()[n + 1]);
        }
    }

    private static void runJacobi(double[][] a, double[] b) {
        printInput("Лабораторная №3. Метод Якоби", a, b);
        IterationResult result = JacobiMethod.solve(a, b, EPSILON, MAX_ITERATIONS);
        printIterationResult(a, b, result, "Суммы модулей строк B");
    }

    private static void runRelaxation(double[][] a, double[] b) {
        printInput("Лабораторная №4. Метод верхней релаксации (SOR)", a, b);
        IterationResult result = RelaxationMethod.solve(a, b, OMEGA, EPSILON, MAX_ITERATIONS);
        printOmegaStudy(a, b, result);
        System.out.printf("%nОсновной расчёт: ω = %.3f%n", OMEGA);
        printIterationResult(a, b, result, "Рекуррентные оценки βᵢ");
    }

    private static void printOmegaStudy(double[][] a, double[] b, IterationResult selected) {
        System.out.println("\nСравнение параметров ω. При ω=1 получаем метод Зейделя.");
        System.out.printf("%7s %13s %6s %17s %17s %17s%n",
                "ω", "q (оценка)", "k", "Δ_k", "Оценка ошибки", "||r||∞");
        for (double omega : TRIAL_OMEGAS) {
            IterationResult result = omega == OMEGA ? selected :
                    RelaxationMethod.solve(a, b, omega, EPSILON, MAX_ITERATIONS);
            double normR = LinearAlgebra.norm(LinearAlgebra.solutionResidual(a, result.x(), b));
            System.out.printf("%7.3f %13.9f %6d %17.9e %17.9e %17.9e%s%n",
                    omega, result.q(), result.iterations(), result.lastChange(),
                    result.errorBound(), normR, omega == OMEGA ? "  ← выбрано" : "");
        }
        System.out.println("Среди испытанных ω > 1 выбрано меньшее k, затем меньшая оценка ошибки.");
    }

    private static void printIterationResult(double[][] a, double[] b, IterationResult result,
                                             String boundTitle) {
        System.out.println("\nИтерационная форма x = Bx + c");
        printMatrix("B", result.system().coefficients(), "%15.9f");
        printVector("c", result.system().constant(), "%15.9f");
        printVector(boundTitle, result.rowBounds(), "%15.9f");
        System.out.printf("q = %.12f < 1. Достаточное условие сходимости выполнено.%n", result.q());
        printVector("Начальное приближение x^(0) = b", b, "%15.9f");
        System.out.printf("ε = %.1e. Остановка: Δ_k = ||x^(k) − x^(k−1)||∞ ≤ ε.%n", EPSILON);

        System.out.printf("%4s", "k");
        for (int i = 1; i <= b.length; i++) {
            System.out.printf("%15s", "x" + i);
        }
        System.out.printf("%16s%n", "Δ_k");
        printIterationRow(0, b, null);
        int k = 1;
        for (IterationResult.Step step : result.history()) {
            printIterationRow(k++, step.x(), step.delta());
        }
        System.out.printf("Количество итераций: %d%n", result.iterations());
        System.out.printf("Последняя разность Δ_k = %.12e%n", result.lastChange());
        System.out.printf("Апостериорная оценка погрешности q/(1−q) · Δ_k = %.12e%n",
                result.errorBound());
        printVector("Решение x", result.x(), "%17.12f");
        printResidual(a, b, result.x());
    }

    private static void printIterationRow(int k, double[] x, Double delta) {
        System.out.printf("%4d", k);
        printRow(x, x.length, "%15.9f");
        if (delta == null) {
            System.out.printf("%16s%n", "—");
        } else {
            System.out.printf("%16.8e%n", delta);
        }
    }

    private static double printResidual(double[][] a, double[] b, double[] x) {
        double[] residual = LinearAlgebra.solutionResidual(a, x, b);
        printVector("Вектор невязки r = Ax − b", residual, "%18.10e");
        double norm = LinearAlgebra.norm(residual);
        System.out.printf("||r||∞ = %.12e%n", norm);
        return norm;
    }

    private static void compareAll(double[][] a, double[] b) {
        printInput("Сравнение всех четырёх методов", a, b);
        var gauss = GaussMethod.solve(a, b);
        var rotations = RotationMethod.solve(a, b);
        var jacobi = JacobiMethod.solve(a, b, EPSILON, MAX_ITERATIONS);
        var relaxation = RelaxationMethod.solve(a, b, OMEGA, EPSILON, MAX_ITERATIONS);
        int n = b.length;
        double[][] solutions = {gauss.x(), rotations.x(), jacobi.x(), relaxation.x()};

        System.out.println("\nРешения системы");
        System.out.printf("%5s %17s %17s %17s %17s%n",
                "i", "Гаусс", "Вращения", "Якоби", "SOR");
        for (int i = 0; i < n; i++) {
            System.out.printf("%5d", i + 1);
            for (double[] x : solutions) {
                System.out.printf(" %17.12f", x[i]);
            }
            System.out.println();
        }
        System.out.println("\nНевязки и вычислительные затраты для одной правой части b");
        System.out.printf("%-15s %16s %16s %6s %10s %7s%n",
                "Метод", "||r||∞", "||x−x_Г||∞", "k", "Операций", "hypot");
        printComparisonRow("Гаусс", a, b, gauss.x(), gauss.x(), "—",
                gaussOperations(n, 1), 0);
        printComparisonRow("Вращения", a, b, rotations.x(), gauss.x(), "—",
                rotationOperations(n, 1, rotations.steps()), rotations.steps().size());
        printComparisonRow("Якоби", a, b, jacobi.x(), gauss.x(),
                Integer.toString(jacobi.iterations()), jacobiOperations(n, jacobi.iterations()), 0);
        printComparisonRow("SOR", a, b, relaxation.x(), gauss.x(),
                Integer.toString(relaxation.iterations()), relaxationOperations(n, relaxation.iterations()), 0);
        System.out.printf("SOR: ω = %.3f. ε Якоби и SOR = %.1e.%n", OMEGA, EPSILON);
        System.out.printf("Оценки ошибки: Якоби %.9e, SOR %.9e.%n",
                jacobi.errorBound(), relaxation.errorBound());
        System.out.printf("Для [b | E]: Гаусс — %d операций, вращения — %d операций и %d hypot.%n",
                gaussOperations(n, n + 1), rotationOperations(n, n + 1, rotations.steps()),
                rotations.steps().size());
        System.out.println("Считаются +, −, ×, ÷ в ходе решения и построении итерационной формы.");
        System.out.println("Проверки, подбор ω, оценка сходимости, det A, вывод и копирование исключены.");
    }

    private static void printComparisonRow(String name, double[][] a, double[] b, double[] x,
                                           double[] reference, String k, int operations, int hypot) {
        double[] r = LinearAlgebra.solutionResidual(a, x, b);
        System.out.printf("%-15s %16.8e %16.8e %6s %10d %7d%n",
                name, LinearAlgebra.norm(r), LinearAlgebra.distance(x, reference), k, operations, hypot);
    }

    private static int gaussOperations(int n, int rhsCount) {
        int targets = n * (n - 1) / 2;
        int trailing = n * (n - 1) * (2 * n - 1) / 6;
        int back = rhsCount * (2 * targets + 2 * n);
        return 2 * (trailing + targets * rhsCount) + targets + back;
    }

    private static int rotationOperations(int n, int rhsCount, List<RotationMethod.Step> steps) {
        int targets = n * (n - 1) / 2;
        int operations = rhsCount * (2 * targets + 2 * n);
        for (RotationMethod.Step step : steps) {
            operations += 6 * (n - 1 - step.column() + rhsCount) + 2;
        }
        return operations;
    }

    private static int jacobiOperations(int n, int iterations) {
        return n * n + 2 * n * (n - 1) * iterations;
    }

    private static int relaxationOperations(int n, int iterations) {
        return n * n + 1 + (2 * n * (n - 1) + 3 * n) * iterations;
    }

    private static void printMatrix(String title, double[][] matrix, String format) {
        System.out.println("\n" + title);
        for (double[] row : matrix) {
            printRow(row, row.length, format);
            System.out.println();
        }
    }

    private static void printVector(String title, double[] vector, String format) {
        System.out.println("\n" + title);
        printRow(vector, vector.length, format);
        System.out.println();
    }

    private static void printRow(double[] row, int length, String format) {
        for (int j = 0; j < length; j++) {
            System.out.printf(format, row[j] == 0 ? 0.0 : row[j]);
        }
    }
}
