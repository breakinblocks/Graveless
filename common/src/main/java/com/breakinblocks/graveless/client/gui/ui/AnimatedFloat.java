package com.breakinblocks.graveless.client.gui.ui;

import net.minecraft.util.Mth;
import net.minecraft.util.Util;

public final class AnimatedFloat {
    private float start;
    private float target;
    private long startTime;
    private long duration;
    private Easing easing = Easing.EASE_OUT;

    public AnimatedFloat(float initial) {
        set(initial);
    }

    public AnimatedFloat easing(Easing easing) {
        this.easing = easing;
        return this;
    }

    public void set(float value) {
        this.start = value;
        this.target = value;
        this.duration = 0;
    }

    public void animateTo(float value, long durationMillis) {
        if (value == target) {
            return;
        }
        this.start = get();
        this.target = value;
        this.startTime = Util.getMillis();
        this.duration = Math.max(0, durationMillis);
    }

    public float follow(float value, long durationMillis) {
        animateTo(value, durationMillis);
        return get();
    }

    public float target() {
        return target;
    }

    public float get() {
        if (duration <= 0) {
            return target;
        }
        long elapsed = Util.getMillis() - startTime;
        if (elapsed >= duration) {
            return target;
        }
        return Mth.lerp(easing.apply((float) elapsed / duration), start, target);
    }
}
