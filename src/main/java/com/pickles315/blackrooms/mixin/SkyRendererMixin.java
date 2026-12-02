package com.pickles315.blackrooms.mixin;

import com.pickles315.blackrooms.BackroomsClientState;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the Overworld sky with a black, moonless night while above the Backrooms floor. */
@Mixin(SkyRenderer.class)
public abstract class SkyRendererMixin {
    @ModifyVariable(method = "renderSkyDisc", at = @At("HEAD"), argsOnly = true)
    private int blackrooms$blackSky(int skyColor) {
        return BackroomsClientState.hideBackroomsBlocks ? skyColor : 0x000000;
    }

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void blackrooms$removeSunrise(CallbackInfo ci) {
        if (!BackroomsClientState.hideBackroomsBlocks) ci.cancel();
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
    private void blackrooms$removeCelestialBodies(CallbackInfo ci) {
        if (!BackroomsClientState.hideBackroomsBlocks) ci.cancel();
    }
}
