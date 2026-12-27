package net.boulangermod.boulanger.block.entity;

import net.boulangermod.boulanger.block.AbstractProcessingBlock;
import net.boulangermod.boulanger.item.ModItems;
import net.boulangermod.boulanger.util.InventoryMergeHelper;
import net.boulangermod.boulanger.screen.SugarRefineryMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.Optional;

public class SugarRefineryBlockEntity extends AbstractProcessingBlockEntity
        implements AbstractProcessingBlock.Tickable {

    public static final int FUEL_SLOT        = 0;
    public static final int SUGARCANE_SLOT   = 1;
    public static final int SUGAR_SLOT       = 2;
    public static final int MOLASSES_SLOT    = 3;
    public static final int BROWN_SUGAR_SLOT = 4;

    private static final int CANE_PER_BATCH         = 4;
    private static final int SUGAR_PER_BATCH        = 2;
    private static final int MOLASSES_PER_BATCH     = 1;
    private static final int BROWN_SUGAR_PER_BATCH  = 1;

    private int burnTime;
    private int burnTimeTotal;
    private int cookTime;
    private int cookTimeTotal = 200;

    public SugarRefineryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SUGAR_REFINERY_BE.get(), pos, state, 5);
    }

    @Override
    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        boolean dirty = false;
        if (burnTime > 0) {
            burnTime--;
            dirty = true;
        }

        Optional<RefiningBatch> batch = planRefiningBatch();

        if (batch.isPresent() && burnTime == 0 && tryStartFuel()) {
            dirty = true;
        }

        if (burnTime > 0 && batch.isPresent()) {
            cookTime++;
            dirty = true;
            if (cookTime >= cookTimeTotal) {
                cookTime = 0;
                applyBatch(batch.get());
                spawnCraftEffects();
            }
        } else if (cookTime > 0) {
            cookTime = Math.max(0, cookTime - 2);
            dirty = true;
        }

        if (dirty) setChanged();
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case FUEL_SLOT -> fuelTime(stack) > 0;
            case SUGARCANE_SLOT -> stack.is(Items.SUGAR_CANE);
            default -> false;
        };
    }

    private boolean tryStartFuel() {
        ItemStack fuel = itemHandler.getStackInSlot(FUEL_SLOT);
        int time = fuelTime(fuel);
        if (time <= 0) return false;

        ItemStack remaining = fuel.copy();
        remaining.shrink(1);
        ItemStack container = fuel.getCraftingRemainingItem();

        // Never discard a fuel container when there is no room for its remainder.
        Optional<ItemStack> fuelAfter = InventoryMergeHelper.merge(
                remaining, container, itemHandler.getSlotLimit(FUEL_SLOT));
        if (fuelAfter.isEmpty()) return false;

        burnTime = burnTimeTotal = time;
        updateInventoryAtomically(() -> itemHandler.setStackInSlot(FUEL_SLOT, fuelAfter.get()));
        return true;
    }

    private Optional<RefiningBatch> planRefiningBatch() {
        ItemStack cane = itemHandler.getStackInSlot(SUGARCANE_SLOT);
        if (!cane.is(Items.SUGAR_CANE) || cane.getCount() < CANE_PER_BATCH) {
            return Optional.empty();
        }

        var sugar = planOutput(SUGAR_SLOT, new ItemStack(Items.SUGAR, SUGAR_PER_BATCH));
        var molasses = planOutput(MOLASSES_SLOT, new ItemStack(ModItems.MOLASSES.get(), MOLASSES_PER_BATCH));
        var brown = planOutput(BROWN_SUGAR_SLOT, new ItemStack(ModItems.BROWN_SUGAR.get(), BROWN_SUGAR_PER_BATCH));
        if (sugar.isEmpty() || molasses.isEmpty() || brown.isEmpty()) return Optional.empty();

        ItemStack caneAfter = cane.copy();
        caneAfter.shrink(CANE_PER_BATCH);
        return Optional.of(new RefiningBatch(caneAfter, sugar.get(), molasses.get(), brown.get()));
    }

    private Optional<ItemStack> planOutput(int slot, ItemStack addition) {
        return InventoryMergeHelper.merge(
                itemHandler.getStackInSlot(slot), addition, itemHandler.getSlotLimit(slot));
    }

    private void applyBatch(RefiningBatch batch) {
        updateInventoryAtomically(() -> {
            itemHandler.setStackInSlot(SUGARCANE_SLOT, batch.caneAfter());
            itemHandler.setStackInSlot(SUGAR_SLOT, batch.sugarAfter());
            itemHandler.setStackInSlot(MOLASSES_SLOT, batch.molassesAfter());
            itemHandler.setStackInSlot(BROWN_SUGAR_SLOT, batch.brownSugarAfter());
        });
    }

    private record RefiningBatch(ItemStack caneAfter, ItemStack sugarAfter,
                                 ItemStack molassesAfter, ItemStack brownSugarAfter) {}

    /** Particle and sound burst when a batch completes. */
    private void spawnCraftEffects() {
        if (!(level instanceof ServerLevel sl)) return;

        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 1.0; // center-top of the stand
        double z = worldPosition.getZ() + 0.5;

        // Poof of fire/smoke
        sl.sendParticles(ParticleTypes.FLAME,       x, y, z, 16, 0.20, 0.05, 0.20, 0.01);
        sl.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 12, 0.15, 0.03, 0.15, 0.01);
        sl.sendParticles(ParticleTypes.WHITE_SMOKE, x, y + 0.05, z, 10, 0.18, 0.04, 0.18, 0.01);

        // Whoosh + crackle
        sl.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE,       SoundSource.BLOCKS, 0.6f, 1.15f + sl.random.nextFloat() * 0.2f);
        sl.playSound(null, worldPosition, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.35f, 0.9f  + sl.random.nextFloat() * 0.2f);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInv, Player player) {
        return new SugarRefineryMenu(id, playerInv, this);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.boulanger.sugar_refinery");
    }

    public ItemStackHandler getInventory() { return itemHandler; }
    public int getBurnTime()      { return burnTime; }
    public int getBurnTimeTotal() { return burnTimeTotal; }
    public int getCookTime()      { return cookTime; }
    public int getCookTimeTotal() { return cookTimeTotal; }

    private static int fuelTime(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        int time = ((IItemStackExtension)(Object) stack).getBurnTime(null);
        if (time > 0) return time;
        return AbstractFurnaceBlockEntity.getFuel().getOrDefault(stack.getItem(), 0);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.saveAdditional(tag, provider);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnTimeTotal", burnTimeTotal);
        tag.putInt("CookTime", cookTime);
        tag.putInt("CookTimeTotal", cookTimeTotal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider provider) {
        super.loadAdditional(tag, provider);
        burnTime      = tag.getInt("BurnTime");
        burnTimeTotal = tag.getInt("BurnTimeTotal");
        cookTime      = tag.getInt("CookTime");
        cookTimeTotal = Math.max(1, tag.getInt("CookTimeTotal"));
    }
}
