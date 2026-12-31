package com.breakinblocks.graveless.client.gui.ui;

public final class Shapes {
    private Shapes() {}

    @FunctionalInterface
    public interface Sink {
        void quad(float x1, float y1, float x2, float y2, float coverage);
    }

    private static float inset(int radius, int height, int row) {
        int edge = Math.min(row, height - 1 - row);
        if (edge >= radius) {
            return 0f;
        }
        float dy = radius - (edge + 0.5f);
        return radius - (float) Math.sqrt(Math.max(0f, (float) radius * radius - dy * dy));
    }

    public static void fill(int x, int y, int w, int h, int radius, Sink sink) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int r = Math.min(radius, Math.min(w, h) / 2);
        int row = 0;
        while (row < h) {
            float inset = inset(r, h, row);
            int end = row + 1;
            while (end < h && inset(r, h, end) == inset) {
                end++;
            }
            segment(x + inset, x + w - inset, y + row, y + end, sink);
            row = end;
        }
    }

    public static void ring(int x, int y, int w, int h, int radius, int width, Sink sink) {
        if (w <= width * 2 || h <= width * 2) {
            fill(x, y, w, h, radius, sink);
            return;
        }
        int r = Math.min(radius, Math.min(w, h) / 2);
        int innerRadius = Math.max(0, r - width);
        int row = 0;
        while (row < h) {
            boolean cap = row < width || row >= h - width;
            float outer = inset(r, h, row);
            float inner = cap ? -1f : width + inset(innerRadius, h - width * 2, row - width);
            int end = row + 1;
            while (end < h
                    && (end < width || end >= h - width) == cap
                    && inset(r, h, end) == outer
                    && (cap || width + inset(innerRadius, h - width * 2, end - width) == inner)) {
                end++;
            }
            if (cap) {
                segment(x + outer, x + w - outer, y + row, y + end, sink);
            } else {
                segment(x + outer, x + inner, y + row, y + end, sink);
                segment(x + w - inner, x + w - outer, y + row, y + end, sink);
            }
            row = end;
        }
    }

    private static void segment(float from, float to, int y1, int y2, Sink sink) {
        if (to <= from) {
            return;
        }
        int first = (int) Math.floor(from);
        int last = (int) Math.floor(to);
        if (first == last) {
            sink.quad(first, y1, first + 1, y2, to - from);
            return;
        }
        int solid = first;
        if (from > first) {
            sink.quad(first, y1, first + 1, y2, first + 1 - from);
            solid = first + 1;
        }
        if (last > solid) {
            sink.quad(solid, y1, last, y2, 1f);
        }
        if (to > last) {
            sink.quad(last, y1, last + 1, y2, to - last);
        }
    }
}
