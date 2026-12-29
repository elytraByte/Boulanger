package net.boulangermod.boulanger.recipe;

import java.util.Map;

/** Targets are baker's percentages. Tolerance is a fraction of each target. */
final class BakerRatios {
    private BakerRatios() {}

    static <K> boolean matches(Map<K, Long> amounts, Map<K, Double> targets, K flour, double tolerance) {
        if (!amounts.keySet().equals(targets.keySet()) || !Double.isFinite(tolerance)
                || tolerance < 0 || tolerance >= 1 || targets.getOrDefault(flour, 0.0) != 100.0) {
            return false;
        }
        long base = amounts.get(flour);
        if (base <= 0) return false;
        for (var entry : targets.entrySet()) {
            double target = entry.getValue();
            long mass = amounts.get(entry.getKey());
            if (mass <= 0 || !Double.isFinite(target) || target <= 0) return false;
            double actual = 100.0 * mass / base;
            if (Math.abs(actual - target) > target * tolerance + Math.ulp(target) * 2) return false;
        }
        return true;
    }
}
