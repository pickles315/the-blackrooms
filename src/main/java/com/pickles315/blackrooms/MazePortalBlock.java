package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Invisible, non-colliding marker occupying each cell of the 2x2 floor portal.
 * The dedicated portal renderer and traversal system will use this block state
 * to identify the aperture without confusing it with an ordinary air gap.
 */
public final class MazePortalBlock extends Block {
    public MazePortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
