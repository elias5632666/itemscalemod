package de.itemsize;

import java.awt.Color;

/** Alle Himmel. Index 0 ist Vanilla; neue nur hinten anhängen, gespeichert wird die Nummer. */
public final class Skies {
    /** sun: feste Sonnenstellung in Grad (0 Mittag, 90 Abend, 180 Nacht), -1 = echte Zeit. anim: 0 fest, 1 Regenbogen, 2 Pulsieren. */
    public record Sky(String name, int top, int horizon, float stars, int sun, int anim) {}

    private static Sky s(String name, int top, int horizon, float stars, int sun) {
        return new Sky(name, 0xFF000000 | top, 0xFF000000 | horizon, stars, sun, 0);
    }

    public static final Sky[] ALL = {
            s("Vanilla", 0x78A7FF, 0xC0D8FF, 0, -1),
            s("Sonnenuntergang", 0x3B2A6E, 0xFF8A4C, 0.2f, 78), s("Sonnenaufgang", 0x5B7FD6, 0xFFB07A, 0.1f, 282),
            s("Goldene Stunde", 0x6C8FD8, 0xFFC95E, 0, 65), s("Pfirsich", 0xFF9A8B, 0xFFD6A5, 0, -1),
            s("Kirschblüte", 0xF48FB1, 0xFFE0EC, 0, -1), s("Lavendel", 0x8E7CC3, 0xE3D4FF, 0, -1),
            s("Zuckerwatte", 0x8EC5FC, 0xFFB6E6, 0, -1), s("Rosa Traum", 0xD16BA5, 0xFFC3A0, 0.3f, -1),
            s("Ozean", 0x0F4C81, 0x5FD3E0, 0, -1), s("Türkis", 0x0BA5A4, 0xB8FFF1, 0, -1),
            s("Eisblau", 0x8FD3FF, 0xF0FBFF, 0, -1), s("Arktis", 0x3A6EA5, 0xD8F3FF, 0.2f, -1),
            s("Klarer Tag", 0x1E6FFF, 0x9FD4FF, 0, 0), s("Tiefblau", 0x0A2A8A, 0x3D7BE0, 0.3f, -1),
            s("Smaragd", 0x046B4A, 0x7CF5B0, 0.2f, -1), s("Toxisch", 0x1B4D0E, 0xA6FF00, 0, -1),
            s("Minze", 0x5EC9A8, 0xE2FFF0, 0, -1), s("Wüste", 0xC98B4B, 0xFFE3A8, 0, -1),
            s("Sandsturm", 0x8A6A3A, 0xD9B571, 0, -1), s("Blutmond", 0x1A0205, 0x8B0F16, 0.6f, 180),
            s("Inferno", 0x3A0500, 0xFF4A00, 0, -1), s("Lava", 0x7A1500, 0xFFA000, 0, -1),
            s("Apokalypse", 0x2B1B17, 0xB5532A, 0, -1), s("Rubin", 0x5A0030, 0xFF4D6D, 0.2f, -1),
            s("Sternennacht", 0x030512, 0x14204A, 1, 180), s("Mitternacht", 0x000000, 0x07070F, 1, 180),
            s("Galaxie", 0x12002E, 0x4B1D8F, 1, 180), s("Nebula", 0x1B0A3A, 0xC0398B, 1, 180),
            s("Kosmos", 0x000814, 0x003566, 1, 180), s("Violette Nacht", 0x14082B, 0x6D3FC0, 0.8f, 180),
            s("Polarnacht", 0x02111B, 0x1FA37A, 0.9f, 180), s("Synthwave", 0x1A0B3B, 0xFF2E97, 0.7f, 90),
            s("Vaporwave", 0x5D3FD3, 0x6FF7E8, 0.4f, -1), s("Cyberpunk", 0x0D0221, 0x00F0FF, 0.6f, 180),
            s("Neon Pink", 0x2A0033, 0xFF00C8, 0.5f, 180), s("Matrix", 0x000A00, 0x00A82D, 0.4f, 180),
            s("Void", 0x000000, 0x000000, 0, 180), s("Schneeweiß", 0xE8EEF5, 0xFFFFFF, 0, -1),
            s("Gewitter", 0x1F2630, 0x5A6675, 0, -1), s("Nebelgrau", 0x77818C, 0xC3CAD1, 0, -1),
            s("Schwarz-Weiß", 0x222222, 0xBBBBBB, 0.5f, -1), s("Bonbon", 0xFF6FD8, 0x3813C2, 0.3f, -1),
            s("Tropen", 0x0093E9, 0xFFE17B, 0, -1), s("Herbst", 0x6B4C7A, 0xE8853A, 0, 70),
            new Sky("Regenbogen", 0xFFFF4D6D, 0xFF4DD0FF, 0.3f, -1, 1),
            new Sky("Aurora", 0xFF04122B, 0xFF21D19F, 1, 180, 2),
            new Sky("Herzschlag", 0xFF1A0008, 0xFFB0003A, 0.5f, 180, 2),
    };

    public static Sky current() {
        return ALL[Math.floorMod(Config.preset().sky, ALL.length)];
    }

    public static boolean active() {
        return Config.data.enabled && Math.floorMod(Config.preset().sky, ALL.length) != 0;
    }

    public static int color(boolean top) {
        Sky sky = current();
        int base = top ? sky.top() : sky.horizon();
        double time = System.currentTimeMillis() / 1000.0;
        if (sky.anim() == 1) return Color.HSBtoRGB((float) (time / 24 + (top ? 0 : 0.18)), 0.65f, 1f);
        if (sky.anim() == 2) {
            float t = (float) (0.75 + 0.25 * Math.sin(time * (top ? 0.9 : 1.6)));
            return 0xFF000000 | (int) ((base >> 16 & 255) * t) << 16 | (int) ((base >> 8 & 255) * t) << 8 | (int) ((base & 255) * t);
        }
        return base;
    }
}
