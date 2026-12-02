package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;

/** Stone-looking Backrooms block with glass-like lighting and conditional rendering. */
public final class BackroomsBlock extends Block {
    public BackroomsBlock(Properties properties) { super(properties); }

    @Override
    public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return BackroomsClientState.hideBackroomsBlocks ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
}
