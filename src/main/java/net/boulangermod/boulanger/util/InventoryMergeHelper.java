package net.boulangermod.boulanger.util;

import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/** Plans a component-aware slot merge without mutating either input stack. */
public final class InventoryMergeHelper {
    private InventoryMergeHelper() {}

    public static Optional<ItemStack> merge(ItemStack existing, ItemStack addition, int slotLimit) {
        if (addition.isEmpty()) return Optional.of(existing.copy());

        int limit = Math.min(slotLimit, addition.getMaxStackSize());
        if (existing.isEmpty()) {
            return addition.getCount() <= limit
                    ? Optional.of(addition.copy()) : Optional.empty();
        }
        if (!ItemStack.isSameItemSameComponents(existing, addition)) return Optional.empty();

        limit = Math.min(limit, existing.getMaxStackSize());
        long combined = (long) existing.getCount() + addition.getCount();
        if (combined > limit) return Optional.empty();

        ItemStack result = existing.copy();
        result.setCount((int) combined);
        return Optional.of(result);
    }
}
