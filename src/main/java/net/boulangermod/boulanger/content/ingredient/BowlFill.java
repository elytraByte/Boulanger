package net.boulangermod.boulanger.content.ingredient;

/** Shared by item predicates and model datagen. Liquid artwork is independent of mass. */
public enum BowlFill {
    POWDER(true, true, "small", "medium", "large"),
    FAT(true, false, "fat_small", "fat_medium", "fat_large"),
    WATER(false, false, "water"),
    MILK(false, true, "milk"),
    OIL(false, false, "oil");

    private final boolean sized;
    private final boolean tintable;
    private final String[] sprites;

    BowlFill(boolean sized, boolean tintable, String... sprites) {
        this.sized = sized;
        this.tintable = tintable;
        this.sprites = sprites;
    }

    public int variants() { return sprites.length; }
    public boolean tintable() { return tintable; }
    public String sprite(int index) { return "filled_bowl_" + sprites[index]; }

    public float predicate(long mg) {
        if (mg <= 0) return 0;
        int size = !sized || mg < 1_000L ? 0 : mg < 1_000_000L ? 1 : 2;
        return threshold(size);
    }

    // Each family has three slots. Values stay exact within the clamped [0,1] range.
    public float threshold(int index) {
        return (1 + 3 * ordinal() + index) / 16.0F;
    }
}
