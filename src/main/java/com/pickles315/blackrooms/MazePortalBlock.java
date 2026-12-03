package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Invisible, non-colliding aperture marker. The real maze geometry is built
 * beneath it, so the opening displays a normal perspective view into the shaft.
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
