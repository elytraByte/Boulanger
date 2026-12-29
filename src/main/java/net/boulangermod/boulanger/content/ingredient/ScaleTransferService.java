package net.boulangermod.boulanger.content.ingredient;

import net.boulangermod.boulanger.content.ingredient.mass.IngredientMassResolver;
import net.boulangermod.boulanger.content.ingredient.mass.IngredientPortioner;
import net.boulangermod.boulanger.content.ingredient.mass.PortionResult;
import net.minecraft.world.item.ItemStack;
import net.boulangermod.boulanger.util.InventoryMergeHelper;
import net.minecraft.world.item.Items;

import java.util.Objects;
import java.util.Optional;

/**
 * Creates a complete proposed scale transaction without mutating any
 * inventory or supplied stack.
 */
public final class ScaleTransferService {
    private ScaleTransferService() {
    }

    public static Optional<Result> plan(
            ItemStack source,
            ItemStack bowls,
            ItemStack existingOutput,
            ItemStack existingResidual,
            int outputSlotLimit,
            int residualSlotLimit,
            long requestedMilligrams
    ) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(bowls, "bowls");
        Objects.requireNonNull(existingOutput, "existingOutput");
        Objects.requireNonNull(existingResidual, "existingResidual");

        if (requestedMilligrams <= 0L
                || source.isEmpty()
                || bowls.isEmpty()
                || !bowls.is(Items.BOWL)) {
            return Optional.empty();
        }

        // Drain one full water bucket, then discard any water beyond the requested dose.
        // Let the portioner return the empty bucket through the normal residual slot.
        long consumedMilligrams = requestedMilligrams;
        if (source.is(Items.WATER_BUCKET)) {
            var water = IngredientMassResolver.resolve(source);
            if (water.isEmpty() || requestedMilligrams > water.get().unitMilligrams()) {
                return Optional.empty();
            }
            consumedMilligrams = water.get().unitMilligrams();
        }

        PortionResult portion = IngredientPortioner.plan(source, consumedMilligrams);

        // A scale must produce exactly the requested mass. The portioner may
        // otherwise return a successful partial transfer when stock is insufficient.
        if (!portion.succeeded()
                || portion.identity() == null
                || portion.transferredMilligrams() != consumedMilligrams) {
            return Optional.empty();
        }

        ItemStack filledBowl =
                WeightedContainerFactory.createFilledBowl(
                        portion.identity(),
                        requestedMilligrams
                );

        if (filledBowl.isEmpty()) {
            return Optional.empty();
        }

        Optional<ItemStack> outputAfter = InventoryMergeHelper.merge(
                existingOutput,
                filledBowl,
                outputSlotLimit
        );

        if (outputAfter.isEmpty()) {
            return Optional.empty();
        }

        Optional<ItemStack> residualAfter = InventoryMergeHelper.merge(
                existingResidual,
                portion.partialRemainder(),
                residualSlotLimit
        );

        if (residualAfter.isEmpty()) {
            return Optional.empty();
        }

        ItemStack bowlsAfter = bowls.copy();
        bowlsAfter.shrink(1);

        if (bowlsAfter.isEmpty()) {
            bowlsAfter = ItemStack.EMPTY;
        }

        return Optional.of(
                new Result(
                        portion.sourceRemainder(),
                        bowlsAfter,
                        outputAfter.get(),
                        residualAfter.get()
                )
        );
    }

    public record Result(
            ItemStack sourceAfter,
            ItemStack bowlsAfter,
            ItemStack outputAfter,
            ItemStack residualAfter
    ) {
        public Result {
            Objects.requireNonNull(sourceAfter, "sourceAfter");
            Objects.requireNonNull(bowlsAfter, "bowlsAfter");
            Objects.requireNonNull(outputAfter, "outputAfter");
            Objects.requireNonNull(residualAfter, "residualAfter");

            sourceAfter = sourceAfter.copy();
            bowlsAfter = bowlsAfter.copy();
            outputAfter = outputAfter.copy();
            residualAfter = residualAfter.copy();
        }
    }
}
