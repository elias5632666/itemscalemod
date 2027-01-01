package de.itemsize.mixin;

import de.itemsize.Skies;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public class SkyMixin {
    @Inject(method = "updateRenderState", at = @At("RETURN"))
    private void x16$sky(ClientWorld world, float tickProgress, Camera camera, SkyRenderState state, CallbackInfo ci) {
        if (!Skies.active() || world.getRegistryKey() != World.OVERWORLD) return;
        Skies.Sky sky = Skies.current();
        state.skyColor = Skies.color(true);
        state.starBrightness = sky.stars();
        state.sunriseAndSunsetColor = 0;
        if (sky.sun() >= 0) {
            float angle = (float) Math.toRadians(sky.sun());
            state.sunAngle = angle;
            state.moonAngle = angle + (float) Math.PI;
            state.starAngle = angle;
        }
    }
}
