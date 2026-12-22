package common;

import java.util.List;

public record IterationResult(IterationSystem system, double[] rowBounds, List<Step> history) {
    public record Step(double[] x, double delta) {}

    public int iterations() {
        return history.size();
    }

    public double[] x() {
        return history.get(history.size() - 1).x();
    }

    public double lastChange() {
        return history.get(history.size() - 1).delta();
    }

    public double q() {
        return LinearAlgebra.norm(rowBounds);
    }

    public double errorBound() {
        double q = q();
        return q / (1 - q) * lastChange();
    }
}
