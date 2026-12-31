package com.breakinblocks.graveless.client.gui.ui;

import java.util.ArrayList;
import java.util.List;

public final class Frost {
    @FunctionalInterface
    public interface Blur {
        void quad(float x1, float y1, float x2, float y2, float dx, float dy, int color);
    }

    private record Panel(int x, int y, int w, int h, int radius, int from, int to, float alpha) {}

    private static final float[][] TAPS = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

    private final List<Panel> panels = new ArrayList<>();
    private final float unit;

    public Frost(float unit) {
        this.unit = unit;
    }

    void add(int x, int y, int w, int h, int radius, int from, int to, float alpha) {
        if (w > 0 && h > 0 && to > from) {
            panels.add(new Panel(x, y, w, h, Math.min(radius, Math.min(w, h) / 2), from, to, alpha));
        }
    }

    public void behind(float spread, Blur sink) {
        for (Panel panel : panels) {
            for (int tap = 0; tap < TAPS.length; tap++) {
                float weight = panel.alpha() / (tap + 1);
                float dx = TAPS[tap][0] * spread;
                float dy = TAPS[tap][1] * spread;
                Shapes.fill(panel.x(), panel.y(), panel.w(), panel.h(), panel.radius(), (x1, y1, x2, y2, coverage) -> {
                    float above = Math.max(y1, panel.from());
                    float below = Math.min(y2, panel.to());
                    if (below <= above) {
                        return;
                    }
                    int shade = Math.round(255 * weight * coverage);
                    int color = shade << 24 | shade << 16 | shade << 8 | shade;
                    sink.quad(x1 / unit, above / unit, x2 / unit, below / unit, dx, dy, color);
                });
            }
        }
    }

    public void around(float left, float top, float right, float bottom, Shapes.Sink sink) {
        int x1 = Math.round(left * unit);
        int x2 = Math.round(right * unit);
        int y2 = Math.round(bottom * unit);
        int row = Math.round(top * unit);
        List<int[]> spans = spans(row, x1, x2);
        for (int y = row + 1; y <= y2; y++) {
            List<int[]> next = y == y2 ? List.of() : spans(y, x1, x2);
            if (y < y2 && same(spans, next)) {
                continue;
            }
            for (int[] span : spans) {
                sink.quad(span[0] / unit, row / unit, span[1] / unit, y / unit, 1);
            }
            spans = next;
            row = y;
        }
    }

    private List<int[]> spans(int row, int from, int to) {
        List<int[]> open = new ArrayList<>();
        open.add(new int[] {from, to});
        for (Panel panel : panels) {
            if (row < Math.max(panel.y(), panel.from()) || row >= Math.min(panel.y() + panel.h(), panel.to())) {
                continue;
            }
            int inset = (int) Math.floor(Shapes.inset(panel.radius(), panel.h(), row - panel.y()));
            int start = panel.x() + inset;
            int end = panel.x() + panel.w() - inset;
            List<int[]> left = new ArrayList<>();
            for (int[] span : open) {
                if (end <= span[0] || start >= span[1]) {
                    left.add(span);
                    continue;
                }
                if (start > span[0]) {
                    left.add(new int[] {span[0], start});
                }
                if (end < span[1]) {
                    left.add(new int[] {end, span[1]});
                }
            }
            open = left;
        }
        return open;
    }

    private static boolean same(List<int[]> a, List<int[]> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i)[0] != b.get(i)[0] || a.get(i)[1] != b.get(i)[1]) {
                return false;
            }
        }
        return true;
    }
}
