package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Stone-looking Backrooms block that does not block Overworld sky light. */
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
}
