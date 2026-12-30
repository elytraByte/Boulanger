package net.boulangermod.boulanger.content.ingredient;

/** Standalone test for the item property thresholds used by the generated overrides. */
public final class BowlFillTest {
    public static void main(String[] args) {
        long[] amounts = {-1, 0, 1, 999, 1000, 999999, 1000000, 4000000};
        int[] sizes = {-1, -1, 0, 0, 1, 1, 2, 2};
        float previous = 0;
        for (var fill : BowlFill.values()) {
            for (int v = 0; v < fill.variants(); v++) {
                float value = fill.threshold(v);
                if (value <= previous || value > 1) throw new AssertionError(fill);
                previous = value;
            }
            for (int i = 0; i < amounts.length; i++) {
                int index = fill == BowlFill.POWDER || fill == BowlFill.FAT ? sizes[i] : 0;
                float expected = amounts[i] <= 0 ? 0 : fill.threshold(index);
                if (fill.predicate(amounts[i]) != expected) {
                    throw new AssertionError(fill + " at " + amounts[i] + " mg");
                }
            }
        }
        System.out.println("Bowl fill boundaries and override order passed");
    }
}
