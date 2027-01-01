package de.itemsize.mixin;

import de.itemsize.Skies;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Färbt den Horizont passend zum Himmel, nicht unter Wasser oder in Lava. */
@Mixin(FogRenderer.class)
public class FogMixin {
    @Inject(method = "getFogColor", at = @At("RETURN"))
    private void x16$fog(Camera camera, float tickProgress, ClientWorld world, int viewDistance, float skyDarkness,
                         CallbackInfoReturnable<Vector4f> cir) {
        if (!Skies.active() || world.getRegistryKey() != World.OVERWORLD) return;
        String in = camera.getSubmersionType().name();
        if (in.equals("WATER") || in.equals("LAVA") || in.equals("POWDER_SNOW")) return;
        int color = Skies.color(false);
        Vector4f fog = cir.getReturnValue();
        fog.set((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, fog.w);
    }
}
