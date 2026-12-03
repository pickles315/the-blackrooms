package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;

/** Stone-looking Backrooms block with height-based client visibility. */
public final class BackroomsBlock extends Block {
    public BackroomsBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return BackroomsClientState.hideBackroomsBlocks
                ? RenderShape.INVISIBLE
                : RenderShape.MODEL;
    }
    @Override
    public boolean propagatesSkylightDown(
            BlockState state,
            net.minecraft.world.level.BlockGetter level,
            BlockPos pos
    ) {
        return true;
    }

}
