package net.boulangermod.boulanger.recipe;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

import javax.annotation.Nullable;

/**
 * Immutable recipe input for dough-processing recipes.
 * Construct a fresh instance per lookup to avoid shared mutable state.
 */
public record DoughProcessInput(ItemStack dough, ItemStack pan, @Nullable StepType action,
                                int elapsedTicks) implements RecipeInput {

    /** The two-stack form is for lookup only. Machines supply their action and elapsed ticks. */
    public DoughProcessInput(ItemStack dough, ItemStack pan) {
        this(dough, pan, null, 0);
    }

    public DoughProcessInput {
        // Normalize null/empty stacks to EMPTY to preserve old behavior
        dough = (dough == null || dough.isEmpty()) ? ItemStack.EMPTY : dough;
        pan   = (pan   == null || pan.isEmpty())   ? ItemStack.EMPTY : pan;
    }

    /** Convenience factory (optional, but helps readability at call sites). */
    public static DoughProcessInput of(ItemStack dough, @Nullable ItemStack pan) {
        return new DoughProcessInput(dough, pan);
    }

    @Override
    public ItemStack getItem(int i) {
        return (i == 0) ? dough : (i == 1 ? pan : ItemStack.EMPTY);
    }

    @Override
    public int size() {
        return 2;
    }

    /** ID-based linkage: reads the process recipe id stored on the dough stack. */
    public @Nullable ResourceLocation getDoughType() {
        var explicit = dough.get(ModDataComponentTypes.DOUGH_PROCESS_TYPE.get());
        var batch = dough.get(ModDataComponentTypes.DOUGH_RECIPE.get());
        if (batch == null || batch.processId() == null) return explicit;
        return explicit == null || explicit.equals(batch.processId()) ? batch.processId() : null;
    }

    /** Back-compat helper for existing call sites that used getPanStack(). */
    public ItemStack getPanStack() {
        return pan;
    }
}
