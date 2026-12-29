package net.boulangermod.boulanger.block.entity;

import net.boulangermod.boulanger.component.ModDataComponentTypes;
import net.boulangermod.boulanger.item.ModItems;
import net.boulangermod.boulanger.recipe.MixingContainer;
import net.boulangermod.boulanger.recipe.ModRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class MixerBlockEntity extends AbstractProcessingBlockEntity {
    public MixerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MIXER.get(), pos, state, 9);
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        var weight = stack.get(ModDataComponentTypes.INGREDIENT_MILLIGRAMS.get());
        return stack.is(ModItems.FILLED_BOWL.get()) && stack.getCount() == 1
                && stack.has(ModDataComponentTypes.INGREDIENT_TYPE.get())
                && weight != null && weight.milligrams() > 0;
    }

    public void insert(Player player, ItemStack held) {
        if (level == null || level.isClientSide()) return;
        for (int i = 0; i < slotCount; i++) {
            if (!itemHandler.getStackInSlot(i).isEmpty()) continue;
            if (!isItemValid(i, held)) break;
            itemHandler.setStackInSlot(i, held.split(1));
            player.displayClientMessage(Component.translatable("mixer.boulanger.added", i + 1, slotCount), true);
            return;
        }
        player.displayClientMessage(Component.translatable("mixer.boulanger.help"), true);
    }

    public void finish(Player player) {
        if (level == null || level.isClientSide()) return;
        var input = new MixingContainer(itemHandler);
        if (input.isEmpty()) {
            player.displayClientMessage(Component.translatable("mixer.boulanger.help"), true);
            return;
        }
        if (player.isShiftKeyDown()) {
            for (int i = 0; i < slotCount; i++) {
                give(player, itemHandler.extractItem(i, 1, false));
            }
            return;
        }
        var matches = level.getRecipeManager().getRecipesFor(ModRecipeTypes.RATIO.get(), input, level);
        if (matches.size() != 1) {
            player.displayClientMessage(Component.translatable(matches.isEmpty()
                    ? "mixer.boulanger.invalid" : "mixer.boulanger.ambiguous"), true);
            return;
        }
        var holder = matches.getFirst();
        var result = holder.value().mix(holder.id(), input);
        if (result.isEmpty()) return;

        var remaining = holder.value().getRemainingItems(input);
        updateInventoryAtomically(() -> {
            for (int i = 0; i < slotCount; i++) itemHandler.setStackInSlot(i, ItemStack.EMPTY);
        });
        give(player, result);
        remaining.forEach(stack -> give(player, stack));
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false);
    }

    // Direct interaction only. No menu or client screen is required.
    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return null;
    }
}
