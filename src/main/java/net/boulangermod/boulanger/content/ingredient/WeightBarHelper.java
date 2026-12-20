package net.boulangermod.boulanger.content.ingredient;

/** Remaining-mass bars for bulk ingredient packages, not recipe progress bars. */
public final class WeightBarHelper {
    private WeightBarHelper() {}

    private static double fraction(long currentMilligrams, long capacityMilligrams) {
        if (capacityMilligrams <= 0L) return 0.0;
        long clamped = Math.max(0L, Math.min(currentMilligrams, capacityMilligrams));
        return (double) clamped / capacityMilligrams;
    }

    public static int getBarWidth(long currentMilligrams, long capacityMilligrams) {
        return (int) Math.round(13.0 * fraction(currentMilligrams, capacityMilligrams));
    }

    public static int getBarColor(long currentMilligrams, long capacityMilligrams) {
        double remaining = fraction(currentMilligrams, capacityMilligrams);
        int red = (int) Math.round((1.0 - remaining) * 255.0);
        int green = (int) Math.round(remaining * 255.0);
        return (red << 16) | (green << 8);
    }
}
