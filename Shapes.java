package de.itemsize;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Glatte runde Formen: jede wird einmal in echter Bildschirmauflösung berechnet
 * und danach als eine einzige Textur gezeichnet.
 */
final class Shapes {
    private record Key(int w, int h, int r, int from, int to, boolean sideways, boolean gloss) {}

    private final Map<Key, Identifier> cache = new HashMap<>();
    private int counter;

    void draw(DrawContext ctx, int x, int y, int w, int h, int r, int from, int to,
              boolean sideways, boolean gloss, float alpha) {
        if (alpha < 0.01f || w <= 0 || h <= 0) return;
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        int pw = w * s, ph = h * s;
        Identifier id = cache.computeIfAbsent(new Key(pw, ph, r * s, from, to, sideways, gloss), this::create);
        int tint = Math.round(Math.min(1f, alpha) * 255) << 24 | 0xFFFFFF;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, pw, ph, pw, ph, tint);
    }

    private Identifier create(Key k) {
        NativeImage image = new NativeImage(k.w, k.h, false);
        float r = Math.min(k.r, Math.min(k.w, k.h) / 2f);
        for (int py = 0; py < k.h; py++) {
            for (int px = 0; px < k.w; px++) {
                float qx = Math.abs(px + 0.5f - k.w / 2f) - (k.w / 2f - r);
                float qy = Math.abs(py + 0.5f - k.h / 2f) - (k.h / 2f - r);
                float ox = Math.max(qx, 0), oy = Math.max(qy, 0);
                float dist = (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - r;
                float cover = Math.max(0, Math.min(1, 0.5f - dist)); // Kantenglättung
                float t = k.sideways ? px / (float) Math.max(1, k.w - 1) : py / (float) Math.max(1, k.h - 1);
                float shine = k.gloss && py < k.h / 2 ? 0.16f * (1f - py / (k.h / 2f)) : 0f;
                int a = Math.round(channel(k, t, 24) * cover);
                int argb = a << 24;
                for (int shift = 0; shift <= 16; shift += 8) {
                    float c = channel(k, t, shift);
                    argb |= Math.round(c + (255 - c) * shine) << shift;
                }
                image.setColorArgb(px, py, argb);
            }
        }
        Identifier id = Identifier.of("itemsize", "shape/" + counter++);
        MinecraftClient.getInstance().getTextureManager()
                .registerTexture(id, new NativeImageBackedTexture(id::toString, image));
        return id;
    }

    private static float channel(Key k, float t, int shift) {
        int from = k.from >>> shift & 255, to = k.to >>> shift & 255;
        return from + (to - from) * t;
    }

    /** Nur zu Beginn eines Frames aufrufen. */
    void trim() {
        if (cache.size() > 500) close();
    }

    void close() {
        cache.values().forEach(MinecraftClient.getInstance().getTextureManager()::destroyTexture);
        cache.clear();
    }
}
