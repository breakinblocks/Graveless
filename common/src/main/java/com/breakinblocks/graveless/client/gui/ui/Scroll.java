package com.breakinblocks.graveless.client.gui.ui;

import net.minecraft.util.Mth;

public final class Scroll {
    private final AnimatedFloat offset = new AnimatedFloat(0);
    private float content;
    private float view;

    public void measure(float content, float view) {
        this.content = content;
        this.view = view;
        if (offset.target() > max()) {
            offset.set(max());
        }
    }

    public float max() {
        return Math.max(0, content - view);
    }

    public float get() {
        return offset.get();
    }

    public float view() {
        return view;
    }

    public float content() {
        return content;
    }

    public void by(float amount) {
        offset.animateTo(Mth.clamp(offset.target() + amount, 0, max()), 120);
    }

    public void jump(float value) {
        offset.set(Mth.clamp(value, 0, max()));
    }

    public void reveal(float top, float bottom) {
        if (top < offset.target()) {
            offset.animateTo(Math.max(0, top), Theme.MOTION);
        } else if (bottom > offset.target() + view) {
            offset.animateTo(Mth.clamp(bottom - view, 0, max()), Theme.MOTION);
        }
    }

    public void reset() {
        offset.set(0);
    }
}
