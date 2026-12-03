package com.pickles315.blackrooms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Stone-looking Backrooms block that does not block Overworld sky light. */
public final class BackroomsBlock extends Block {
    public BackroomsBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected int getLightBlock(BlockState state) {
        // Backrooms blocks must never attenuate skylight, regardless of their
        // full-cube collision shape or the chunk's position.
        return 0;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        // Disable ambient-occlusion darkening on and around Backrooms blocks.
        return 1.0F;
    }

    @Override
    protected int getLightBlock(BlockState state) {
        // Backrooms blocks never attenuate skylight.
        return 0;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        // Prevent ambient-occlusion darkening from Backrooms block geometry.
        return 1.0F;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return BackroomsClientState.hideBackroomsBlocks
                ? RenderShape.INVISIBLE
                : RenderShape.MODEL;
    }
}
