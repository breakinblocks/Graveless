package com.breakinblocks.graveless.client.gui.ui;

public enum Easing {
    LINEAR,
    EASE_OUT,
    BACK_OUT;

    public float apply(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return switch (this) {
            case LINEAR -> t;
            case EASE_OUT -> 1f - (1f - t) * (1f - t);
            case BACK_OUT -> {
                float c1 = 1.70158f;
                float c3 = c1 + 1f;
                yield 1f + c3 * (float) Math.pow(t - 1f, 3) + c1 * (float) Math.pow(t - 1f, 2);
            }
        };
    }
}
