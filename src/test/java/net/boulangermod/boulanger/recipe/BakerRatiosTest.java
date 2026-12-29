package net.boulangermod.boulanger.recipe;

import java.util.HashMap;
import java.util.Map;

/** Standalone Java 21 checks. No game bootstrap or test framework required. */
public final class BakerRatiosTest {
    private static final Map<String, Double> WHITE = targets(64);
    private static final Map<String, Double> WHEAT = targets(72);

    private static Map<String, Double> targets(double hydration) {
        return Map.of("flour", 100.0, "water", hydration, "salt", 2.0, "yeast", 1.0);
    }

    private static void check(String name, boolean expected, Map<String, Long> batch,
                              Map<String, Double> targets, double tolerance) {
        if (BakerRatios.matches(batch, targets, "flour", tolerance) != expected) {
            throw new AssertionError(name);
        }
    }

    public static void main(String[] args) {
        var batch = new HashMap<>(Map.of("flour", 500000L, "water", 320000L, "salt", 10000L, "yeast", 5000L));
        check("exact white", true, batch, WHITE, 0);
        check("wrong hydration", false, batch, WHEAT, .02);
        batch.put("water", 360000L);
        check("whole wheat", true, batch, WHEAT, .02);
        batch.replaceAll((key, value) -> value / 2);
        check("half batch", true, batch, WHEAT, .02);
        batch.put("yeast", 2550L);
        check("upper limit", true, batch, WHEAT, .02);
        batch.put("yeast", 2551L);
        check("1 mg outside", false, batch, WHEAT, .02);
        batch.put("yeast", 2450L);
        check("lower limit", true, batch, WHEAT, .02);
        check("negative tolerance", false, batch, WHEAT, -.01);
        check("invalid target", false, batch, targets(Double.NaN), .02);
        batch.put("sugar", 1L);
        check("extra ingredient", false, batch, WHEAT, .02);
        batch.remove("sugar");
        batch.remove("salt");
        check("missing ingredient", false, batch, WHEAT, .02);
        batch.put("salt", 5000L);
        batch.put("flour", 0L);
        check("zero flour", false, batch, WHEAT, .02);
        check("empty", false, Map.of(), Map.of(), .02);
        System.out.println("13 baker ratio checks passed");
    }
}
