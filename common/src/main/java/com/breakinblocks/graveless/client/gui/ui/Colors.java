package com.breakinblocks.graveless.client.gui.ui;

import net.minecraft.util.Mth;

public final class Colors {
    private Colors() {}

    public static int alpha(int color) {
        return color >>> 24;
    }

    public static int withAlpha(int color, int alpha) {
        return Math.clamp(alpha, 0, 255) << 24 | color & 0xFFFFFF;
    }

    public static int multiplyAlpha(int color, float factor) {
        return factor == 1f ? color : withAlpha(color, Math.round(alpha(color) * factor));
    }

    public static int lerp(float t, int from, int to) {
        if (t <= 0f) {
            return from;
        }
        if (t >= 1f) {
            return to;
        }
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            out |= Math.round(Mth.lerp(t, from >>> shift & 255, to >>> shift & 255)) << shift;
        }
        return out;
    }
}
