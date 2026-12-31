package com.breakinblocks.graveless.client.gui.ui;

import com.breakinblocks.graveless.Graveless;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class Ui {
    public enum Variant {
        NORMAL,
        PRIMARY,
        DANGER,
        GHOST,
        GHOST_DANGER
    }

    @FunctionalInterface
    public interface Drag {
        void move(double mouseX, double mouseY, double dx, double dy);
    }

    private record Area(float x, float y, float w, float h) {
        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }

        Area intersect(Area other) {
            float left = Math.max(x, other.x);
            float top = Math.max(y, other.y);
            return new Area(
                    left,
                    top,
                    Math.max(0, Math.min(x + w, other.x + other.w) - left),
                    Math.max(0, Math.min(y + h, other.y + other.h) - top));
        }
    }

    private record Region(String id, Area area, Runnable action, Drag drag, boolean repeat) {}

    private record ScrollArea(Area area, Scroll scroll) {}

    private static final long REPEAT_DELAY = 380;
    private static final long REPEAT_INTERVAL = 55;

    private final Map<String, AnimatedFloat> animations = new HashMap<>();
    private List<Region> regions = new ArrayList<>();
    private List<Region> previous = new ArrayList<>();
    private List<ScrollArea> scrolls = new ArrayList<>();
    private List<ScrollArea> previousScrolls = new ArrayList<>();
    private GuiGraphics graphics;
    private Font font;
    private int unit = 1;
    private double mouseX;
    private double mouseY;
    private float alpha = 1f;
    private String hot = "";
    private String held = "";
    private long nextRepeat;
    private Drag dragging;
    private Area clip;
    private List<FormattedCharSequence> tip;
    private Runnable tipOverride;

    public void begin(GuiGraphics graphics, double mouseX, double mouseY) {
        Minecraft minecraft = Minecraft.getInstance();
        this.graphics = graphics;
        this.font = minecraft.font;
        this.unit = Math.max(1, (int) Math.round(minecraft.getWindow().getGuiScale()));
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.alpha = 1f;
        this.clip = null;
        this.tip = null;
        this.tipOverride = null;
        previous = regions;
        previousScrolls = scrolls;
        regions = new ArrayList<>();
        scrolls = new ArrayList<>();
        Region top = at(previous, mouseX, mouseY);
        hot = top == null || dragging != null ? "" : top.id();
    }

    public void end() {
        flush();
        if (!held.isEmpty() && held.equals(hot) && Util.getMillis() >= nextRepeat) {
            nextRepeat = Util.getMillis() + REPEAT_INTERVAL;
            Region region = at(regions, mouseX, mouseY);
            if (region != null && region.id().equals(held) && region.action() != null) {
                region.action().run();
            }
        }
        if (dragging != null) {
            return;
        }
        if (tipOverride != null) {
            tipOverride.run();
        } else if (tip != null) {
            drawTip();
        }
    }

    private static Region at(List<Region> regions, double x, double y) {
        for (int i = regions.size() - 1; i >= 0; i--) {
            if (regions.get(i).area().contains(x, y)) {
                return regions.get(i);
            }
        }
        return null;
    }

    public boolean press(double x, double y) {
        Region region = at(regions, x, y);
        if (region == null) {
            return false;
        }
        if (region.drag() != null) {
            dragging = region.drag();
            dragging.move(x, y, 0, 0);
        }
        if (region.repeat()) {
            held = region.id();
            nextRepeat = Util.getMillis() + REPEAT_DELAY;
        }
        if (region.action() != null) {
            region.action().run();
        }
        return true;
    }

    public boolean drag(double x, double y, double dx, double dy) {
        if (dragging == null) {
            return false;
        }
        dragging.move(x, y, dx, dy);
        return true;
    }

    public void release() {
        dragging = null;
        held = "";
    }

    public boolean wheel(double x, double y, double amount) {
        for (int i = scrolls.size() - 1; i >= 0; i--) {
            if (scrolls.get(i).area().contains(x, y)) {
                scrolls.get(i).scroll().by((float) -amount * 27);
                return true;
            }
        }
        Region region = at(regions, x, y);
        return region != null && region.drag() == null;
    }

    public GuiGraphics graphics() {
        return graphics;
    }

    public Font font() {
        return font;
    }

    public int unit() {
        return unit;
    }

    public float alpha() {
        return alpha;
    }

    public void alpha(float alpha) {
        this.alpha = Mth.clamp(alpha, 0f, 1f);
    }

    public boolean hot(String id) {
        return hot.equals(id);
    }

    public float anim(String id, boolean on) {
        return animations
                .computeIfAbsent(id, key -> new AnimatedFloat(on ? 1 : 0))
                .follow(on ? 1 : 0, Theme.MOTION);
    }

    public void flush() {
        graphics.flush();
    }

    public float snap(float value) {
        return (float) Math.round(value * unit) / unit;
    }

    private int px(float value) {
        return Math.round(value * unit);
    }

    public void region(String id, float x, float y, float w, float h, Runnable action) {
        region(id, x, y, w, h, action, null, false);
    }

    public void region(String id, float x, float y, float w, float h, Runnable action, Drag drag, boolean repeat) {
        Area area = new Area(x, y, w, h);
        regions.add(new Region(id, clip == null ? area : area.intersect(clip), action, drag, repeat));
    }

    public void fill(float x, float y, float w, float h, float radius, int color) {
        shape(x, y, w, h, radius, 0, color);
    }

    public void ring(float x, float y, float w, float h, float radius, int color) {
        shape(x, y, w, h, radius, 1, color);
    }

    private void shape(float x, float y, float w, float h, float radius, int border, int color) {
        int tint = Colors.multiplyAlpha(color, alpha);
        if (Colors.alpha(tint) == 0) {
            return;
        }
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f pose = graphics.pose().last().pose();
        float scale = 1f / unit;
        Shapes.Sink sink = (x1, y1, x2, y2, coverage) -> {
            int shade = Colors.multiplyAlpha(tint, coverage);
            buffer.addVertex(pose, x1 * scale, y1 * scale, 0).setColor(shade);
            buffer.addVertex(pose, x1 * scale, y2 * scale, 0).setColor(shade);
            buffer.addVertex(pose, x2 * scale, y2 * scale, 0).setColor(shade);
            buffer.addVertex(pose, x2 * scale, y1 * scale, 0).setColor(shade);
        };
        int left = px(x);
        int top = px(y);
        int width = px(x + w) - left;
        int height = px(y + h) - top;
        if (border > 0) {
            Shapes.ring(left, top, width, height, px(radius), border * unit, sink);
        } else {
            Shapes.fill(left, top, width, height, px(radius), sink);
        }
    }

    public void shadow(float x, float y, float w, float h, float radius, int blur, int color) {
        for (int i = blur; i >= 1; i--) {
            float fade = 1f - i / (float) (blur + 1);
            ring(x - i, y - i, w + i * 2, h + i * 2, radius + i, Colors.multiplyAlpha(color, fade * fade));
        }
    }

    public void glass(Frost frost, float x, float y, float w, float h, float radius, int fill, int border) {
        if (frost != null) {
            int left = px(x);
            int top = px(y);
            frost.fill(this, left, top, px(x + w) - left, px(y + h) - top, px(radius));
        }
        fill(x, y, w, h, radius, fill);
        ring(x, y, w, h, radius, border);
        fill(x + radius, y + 1, w - radius * 2, 1, 0, Theme.HIGHLIGHT);
    }

    public void vignette(float x, float y, float w, float h, float radius, int color) {
        int steps = 96;
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f pose = graphics.pose().last().pose();
        float cx = x + w / 2;
        float cy = y + h / 2;
        int clear = Colors.withAlpha(color, 0);
        for (int i = 0; i < steps; i++) {
            float[] a = rim(w, h, radius, i, steps);
            float[] b = rim(w, h, radius, i + 1, steps);
            buffer.addVertex(pose, cx + a[0], cy + a[1], 0).setColor(clear);
            buffer.addVertex(pose, cx + a[2], cy + a[3], 0).setColor(shade(color, w, h, a));
            buffer.addVertex(pose, cx + b[2], cy + b[3], 0).setColor(shade(color, w, h, b));
            buffer.addVertex(pose, cx + b[0], cy + b[1], 0).setColor(clear);
        }
    }

    private static int shade(int color, float w, float h, float[] point) {
        double reach = Math.hypot(point[2] / w, point[3] / h) * Math.sqrt(2);
        return Colors.multiplyAlpha(color, Mth.clamp((float) (reach - 0.45) / 0.55f, 0f, 1f));
    }

    private static float[] rim(float w, float h, float radius, int step, int steps) {
        double angle = -Math.PI * 2 * step / steps;
        float dx = (float) Math.cos(angle) * w;
        float dy = (float) Math.sin(angle) * h;
        float low = 0;
        float high = 1;
        for (int i = 0; i < 14; i++) {
            float mid = (low + high) / 2;
            float qx = Math.abs(dx * mid) - w / 2 + radius;
            float qy = Math.abs(dy * mid) - h / 2 + radius;
            double outside = Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - radius;
            if (outside > 0) {
                high = mid;
            } else {
                low = mid;
            }
        }
        float inner = 0.45f / (float) Math.sqrt(2);
        return new float[] {dx * inner, dy * inner, dx * low, dy * low};
    }

    public void text(Component text, float x, float y, int color) {
        text(text.getVisualOrderText(), x, y, color);
    }

    public void text(FormattedCharSequence text, float x, float y, int color) {
        int tint = Colors.multiplyAlpha(color, alpha);
        if (Colors.alpha(tint) < 8) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(snap(x), snap(y), 0);
        graphics.drawString(font, text, 0, 0, tint);
        graphics.pose().popPose();
    }

    public void textCentered(Component text, float centerX, float y, float maxWidth, int color) {
        float width = Math.min(font.width(text), maxWidth);
        textFit(text, centerX - width / 2, y, maxWidth, color);
    }

    public void textFit(Component text, float x, float y, float maxWidth, int color) {
        if (font.width(text) <= maxWidth) {
            text(text, x, y, color);
            return;
        }
        FormattedText cut = font.substrByWidth(text, Math.max(0, (int) maxWidth - font.width("...")));
        text(Component.literal(cut.getString() + "..."), x, y, color);
    }

    public float paragraph(Component text, float x, float y, float width, int color) {
        for (FormattedCharSequence line : font.split(text, Math.max(8, (int) width))) {
            text(line, x, y, color);
            y += 9;
        }
        return y;
    }

    public int lines(Component text, float width) {
        return font.split(text, Math.max(8, (int) width)).size();
    }

    public void icon(String name, float x, float y, int color) {
        flush();
        int tint = Colors.multiplyAlpha(color, alpha);
        graphics.pose().pushPose();
        graphics.pose().translate(snap(x), snap(y), 0);
        RenderSystem.enableBlend();
        graphics.setColor(
                (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, (tint >>> 24) / 255f);
        graphics.blit(texture(name), 0, 0, 8, 8, 0, 0, 16, 16, 16, 16);
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    private static ResourceLocation texture(String icon) {
        return Graveless.id("textures/gui/icon/" + icon + ".png");
    }

    public void head(PlayerSkin skin, float x, float y) {
        flush();
        graphics.pose().pushPose();
        graphics.pose().translate(snap(x), snap(y), 0);
        PlayerFaceRenderer.draw(graphics, skin, 0, 0, 8);
        graphics.pose().popPose();
    }

    public void item(ItemStack stack, float x, float y, float size, boolean decorations) {
        flush();
        graphics.pose().pushPose();
        graphics.pose().translate(snap(x), snap(y), 0);
        graphics.pose().scale(size / 16f, size / 16f, 1);
        graphics.renderItem(stack, 0, 0);
        if (decorations) {
            graphics.renderItemDecorations(font, stack, 0, 0);
        }
        graphics.pose().popPose();
    }

    public void beginClip(float x, float y, float w, float h) {
        flush();
        Matrix4f pose = graphics.pose().last().pose();
        Vector3f from = pose.transformPosition(x, y, 0, new Vector3f());
        Vector3f to = pose.transformPosition(x + w, y + h, 0, new Vector3f());
        graphics.enableScissor(Math.round(from.x), Math.round(from.y), Math.round(to.x), Math.round(to.y));
        clip = new Area(x, y, w, h);
    }

    public void endClip() {
        flush();
        graphics.disableScissor();
        clip = null;
    }

    public float beginScroll(Scroll scroll, float x, float y, float w, float h, float content) {
        scroll.measure(content, h);
        scrolls.add(new ScrollArea(new Area(x, y, w + 6, h), scroll));
        beginClip(x, y, w, h);
        return y - snap(scroll.get());
    }

    public void endScroll(String id, Scroll scroll, float barX, float y, float h) {
        endClip();
        if (scroll.max() <= 0) {
            return;
        }
        float thumb = Math.max(10, h * h / scroll.content());
        float top = y + (h - thumb) * scroll.get() / scroll.max();
        fill(barX, y, 3, h, 1.5f, Theme.TRACK);
        fill(barX, top, 3, thumb, 1.5f, Colors.lerp(anim(id, hot(id)), Theme.THUMB, Theme.PRIMARY));
        region(
                id,
                barX - 2,
                y,
                7,
                h,
                null,
                (mx, my, dx, dy) -> scroll.jump((float) ((my - y - thumb / 2) / (h - thumb)) * scroll.max()),
                false);
    }

    public float buttonWidth(Component label, String icon) {
        float width = label == null ? 14 : font.width(label) + 12;
        return label != null && icon != null ? width + 11 : width;
    }

    public void button(
            String id,
            float x,
            float y,
            float w,
            Component label,
            String icon,
            Variant variant,
            boolean enabled,
            Component tooltip,
            Runnable action) {
        boolean ghost = variant == Variant.GHOST || variant == Variant.GHOST_DANGER;
        float hover = anim(id, enabled && hot(id));
        int fill;
        int border = Theme.BORDER;
        int color = Theme.TEXT;
        if (!enabled) {
            fill = ghost ? 0 : Theme.BUTTON_DISABLED;
            color = Theme.DISABLED;
        } else if (variant == Variant.PRIMARY) {
            fill = Colors.lerp(hover, Theme.PRIMARY, 0xFFA6E2FF);
            border = fill;
            color = Theme.ON_PRIMARY;
        } else if (variant == Variant.DANGER) {
            fill = Colors.lerp(hover, 0xFFC64B4B, 0xFFE05A5A);
            border = fill;
        } else {
            fill = Colors.lerp(hover, ghost ? 0x00FFFFFF : Theme.BUTTON, Theme.BUTTON_HOVER);
            color = variant == Variant.GHOST_DANGER ? Theme.NEGATIVE : Theme.TEXT;
        }
        fill(x, y, w, 14, Theme.CONTROL, fill);
        if (!ghost) {
            ring(x, y, w, 14, Theme.CONTROL, border);
        }
        float textX = x + 6;
        if (label == null) {
            textX = x + (w - 8) / 2;
        } else {
            float content = Math.min(font.width(label), w - 8) + (icon == null ? 0 : 11);
            textX = Math.max(x + 4, x + (w - content) / 2);
        }
        if (icon != null) {
            icon(icon, textX, y + 3, color);
            textX += 11;
        }
        if (label != null) {
            float room = x + w - 4 - textX;
            if (variant == Variant.PRIMARY && enabled) {
                plain(label, textX, y + 3, room, color);
            } else {
                textFit(label, textX, y + 3, room, color);
            }
        }
        if (tooltip != null && hot(id)) {
            tip(tooltip);
        }
        region(id, x, y, w, 14, enabled ? action : null);
    }

    private void plain(Component label, float x, float y, float maxWidth, int color) {
        String text = label.getString();
        if (font.width(text) > maxWidth) {
            text = font.plainSubstrByWidth(text, Math.max(0, (int) maxWidth - font.width("..."))) + "...";
        }
        graphics.pose().pushPose();
        graphics.pose().translate(snap(x), snap(y), 0);
        graphics.drawString(font, text, 0, 0, Colors.multiplyAlpha(color, alpha), false);
        graphics.pose().popPose();
    }

    public void toggle(String id, float x, float y, boolean on, Runnable action) {
        float state = anim(id + "/on", on);
        float hover = anim(id, hot(id));
        fill(x, y, 20, 10, 5, Colors.lerp(state, Theme.INSET, 0x807DD3FC));
        ring(x, y, 20, 10, 5, Colors.lerp(Math.max(state, hover * 0.5f), Theme.BORDER, Theme.PRIMARY));
        fill(x + 2 + 10 * state, y + 2, 6, 6, 3, Colors.lerp(state, Theme.DIM, Theme.TEXT));
        region(id, x - 2, y - 2, 24, 14, action);
    }

    public float tagWidth(Component label) {
        return font.width(label) + 9;
    }

    public void tag(Component label, float x, float y, int color) {
        float w = tagWidth(label);
        fill(x, y, w, 11, 5, Colors.multiplyAlpha(color, 0.18f));
        ring(x, y, w, 11, 5, Colors.multiplyAlpha(color, 0.6f));
        text(label, x + 5, y + 2, color);
    }

    public void tip(Component text) {
        tip = font.split(text, 170);
    }

    public void tip(List<Component> lines) {
        tip = new ArrayList<>();
        for (Component line : lines) {
            tip.addAll(font.split(line, 190));
        }
    }

    public void tip(Runnable draw) {
        tipOverride = draw;
    }

    private void drawTip() {
        int width = 0;
        for (FormattedCharSequence line : tip) {
            width = Math.max(width, font.width(line));
        }
        float w = width + 10;
        float h = tip.size() * 10 + 6;
        float x = (float) mouseX + 9;
        float y = (float) mouseY - 10;
        if (x + w > graphics.guiWidth() - 4) {
            x = (float) mouseX - w - 5;
        }
        x = Math.max(4, x);
        y = Mth.clamp(y, 4, Math.max(4, graphics.guiHeight() - h - 4));
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        shadow(x, y, w, h, Theme.CONTROL, 3, 0x90000000);
        fill(x, y, w, h, Theme.CONTROL, Theme.POPOVER);
        ring(x, y, w, h, Theme.CONTROL, Theme.BORDER);
        for (int i = 0; i < tip.size(); i++) {
            text(tip.get(i), x + 5, y + 4 + i * 10, Theme.TEXT);
        }
        flush();
        graphics.pose().popPose();
    }
}
