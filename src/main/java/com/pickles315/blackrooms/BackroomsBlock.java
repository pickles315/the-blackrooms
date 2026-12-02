package com.pickles315.blackrooms;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Method;

/** Stone-looking Backrooms block with glass-like lighting and conditional rendering. */
public final class BackroomsBlock extends Block {
    public BackroomsBlock(Properties properties) { super(properties); }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // Iris renders terrain a second time from the sun's viewpoint to build
        // its shadow map. Keep Backrooms geometry out of that pass so the
        // floating floor/roof cannot cast shadows onto the Overworld below.
        // Reflection keeps Iris optional: the mod still works without it.
        if (IrisShadowPass.isActive()) {
            return RenderShape.INVISIBLE;
        }
        return BackroomsClientState.hideBackroomsBlocks ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    private static final class IrisShadowPass {
        private static final Object API;
        private static final Method IS_RENDERING_SHADOW_PASS;

        static {
            Object api = null;
            Method method = null;
            try {
                Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = apiClass.getMethod("getInstance").invoke(null);
                method = apiClass.getMethod("isRenderingShadowPass");
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // Iris is not installed, or an older incompatible API is present.
            }
            API = api;
            IS_RENDERING_SHADOW_PASS = method;
        }

        private static boolean isActive() {
            if (API == null || IS_RENDERING_SHADOW_PASS == null) return false;
            try {
                return Boolean.TRUE.equals(IS_RENDERING_SHADOW_PASS.invoke(API));
            } catch (ReflectiveOperationException | LinkageError ignored) {
                return false;
            }
        }
    }
}
