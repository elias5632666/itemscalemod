package de.itemsize.mixin;

import de.itemsize.Config;
import de.itemsize.ScaleHolder;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void itemsize$update(ItemEntity entity, ItemEntityRenderState state, float tickProgress, CallbackInfo ci) {
        Item item = entity.getStack().getItem();
        boolean on = Config.data.enabled;
        ScaleHolder holder = (ScaleHolder) state;
        holder.itemsize$setScale(on ? Config.scale(item) : 1.0f);
        holder.itemsize$setMarker(on && Config.hitbox(item));
        holder.itemsize$setColor(Config.COLORS[Config.colorIndex(item)]);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At("HEAD"))
    private void itemsize$push(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
        float s = ((ScaleHolder) state).itemsize$getScale();
        matrices.push();
        if (((ScaleHolder) state).itemsize$hasMarker()) {
            // echte Item-Hitbox (0,25 Block), bleibt unskaliert
            int color = ((ScaleHolder) state).itemsize$getColor();
            queue.submitCustom(matrices, RenderLayers.lines(), (entry, buffer) -> itemsize$box(entry, buffer, color));
        }
        // Schweben und Bodenabstand nicht mitskalieren, damit das Item normal liegt
        float lift = MathHelper.sin(state.age / 10.0f + state.uniqueOffset) * 0.1f + 0.1f + 0.0625f;
        matrices.translate(0.0f, lift * (1.0f - s), 0.0f);
        matrices.scale(s, s, s);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V", at = @At("RETURN"))
    private void itemsize$pop(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera, CallbackInfo ci) {
        matrices.pop();
    }

    @Unique
    private static void itemsize$box(MatrixStack.Entry entry, VertexConsumer buffer, int color) {
        float r = 0.125f, h = 0.25f, y = 0.005f;
        for (float a : new float[]{-r, r}) {
            for (float b : new float[]{-r, r}) {
                itemsize$line(entry, buffer, color, a, y, b, a, h, b);
            }
            for (float level : new float[]{y, h}) {
                itemsize$line(entry, buffer, color, -r, level, a, r, level, a);
                itemsize$line(entry, buffer, color, a, level, -r, a, level, r);
            }
        }
    }

    @Unique
    private static void itemsize$line(MatrixStack.Entry entry, VertexConsumer buffer, int color,
                                      float x1, float y1, float z1, float x2, float y2, float z2) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
        buffer.vertex(entry, x1, y1, z1).color(color).normal(entry, dx / len, dy / len, dz / len).lineWidth(2.0f);
        buffer.vertex(entry, x2, y2, z2).color(color).normal(entry, dx / len, dy / len, dz / len).lineWidth(2.0f);
    }
}
