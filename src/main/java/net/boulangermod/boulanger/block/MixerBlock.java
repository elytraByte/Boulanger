package net.boulangermod.boulanger.block;

import com.mojang.serialization.MapCodec;
import net.boulangermod.boulanger.block.entity.MixerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MixerBlock extends AbstractProcessingBlock {
    public static final MapCodec<MixerBlock> CODEC = simpleCodec(MixerBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 2, 15),
            box(5, 2, 5, 11, 16, 11), box(2, 2, 2, 14, 9, 14),
            box(1, 12, 1, 15, 16, 15));

    public MixerBlock(Properties properties) {
        super(properties);
    }

    @Override protected MapCodec<MixerBlock> codec() { return CODEC; }
    @Override protected VoxelShape baseShape(BlockState state) { return SHAPE; }
    @Override protected boolean occludesLight() { return false; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MixerBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MixerBlockEntity mixer) {
            mixer.insert(player, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MixerBlockEntity mixer) {
            mixer.finish(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
