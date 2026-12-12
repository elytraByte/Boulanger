
package net.boulangermod.boulanger.block;

import com.mojang.serialization.MapCodec;
import net.boulangermod.boulanger.block.entity.SugarRefineryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class SugarRefineryBlock extends AbstractProcessingBlock {

    public static final MapCodec<SugarRefineryBlock> CODEC =
            simpleCodec(SugarRefineryBlock::new);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(3, 2, 3, 13, 10, 13),
            Block.box(5, 10, 5, 11, 13, 11)
    ).optimize();

    public SugarRefineryBlock(Properties properties) {
        super(properties, SugarRefineryBlockEntity::new);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape baseShape(BlockState state) {
        return SHAPE;
    }

    @Override
    protected boolean occludesLight() {
        return false;
    }

    @Override
    public void animateTick(
            BlockState state,
            Level level,
            BlockPos pos,
            RandomSource random
    ) {
        if (random.nextInt(10) == 0) {
            double x = pos.getX() + 0.5D;
            double y = pos.getY() + 0.7D;
            double z = pos.getZ() + 0.5D;

            level.addParticle(
                    ParticleTypes.WHITE_SMOKE,
                    x, y, z,
                    0.0D, 0.0D, 0.0D
            );
        }
    }
}
