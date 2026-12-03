package com.pickles315.blackrooms.mixin;

import com.pickles315.blackrooms.BackroomsClientState;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies a local nighttime lightmap while the camera is in the Backrooms.
 * This is client-side only, so the Overworld's actual time is never changed.
 */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class BackroomsLightmapMixin {
    @Inject(method = "extract", at = @At("RETURN"))
    private void blackrooms$applyNightLighting(
            LightmapRenderState renderState,
            float partialTicks,
            CallbackInfo ci
    ) {
        if (BackroomsClientState.hideBackroomsBlocks) {
            return;
        }

        // Remove daylight contribution while retaining normal block-light
        // contribution, so future lamps and other light sources still work.
        renderState.skyFactor = 0.0F;
        renderState.skyLightColor = new Vector3f(0.018F, 0.016F, 0.013F);
        renderState.ambientColor = new Vector3f(0.018F, 0.016F, 0.013F);
    }
}
