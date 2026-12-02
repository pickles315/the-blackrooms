package com.pickles315.blackrooms.mixin;

import com.pickles315.blackrooms.BackroomsClientState;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides the loaded-chunk boundary with a gradual, dark warm-gray distance fog.
 * Only applies while the player is in the Backrooms and not submerged in fluid.
 */
@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    private static final float FOG_START_RATIO = 0.55F;
    private static final float FOG_END_RATIO = 0.82F;

    @Inject(method = "setupFog", at = @At("RETURN"))
    private void blackrooms$extendDistanceFog(
            Camera camera,
            int renderDistanceInChunks,
            DeltaTracker deltaTracker,
            float darkenWorldAmount,
            ClientLevel level,
            CallbackInfoReturnable<FogData> cir
    ) {
        if (BackroomsClientState.hideBackroomsBlocks
                || camera.getFluidInCamera() != FogType.NONE) {
            return;
        }

        FogData fog = cir.getReturnValue();
        float viewDistance = renderDistanceInChunks * 16.0F;
        float fogEnd = viewDistance * FOG_END_RATIO;

        // Start fading well before the chunk boundary so unloaded terrain is
        // never exposed as a sharp wall. The muted warm charcoal fits the halls.
        fog.renderDistanceStart = viewDistance * FOG_START_RATIO;
        fog.renderDistanceEnd = fogEnd;
        fog.skyEnd = Math.min(fog.skyEnd, fogEnd);
        fog.color.set(0.035F, 0.032F, 0.025F, 1.0F);
    }
}
