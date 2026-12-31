package com.breakinblocks.graveless.client.gui;

import com.breakinblocks.graveless.client.gui.ui.Colors;
import com.breakinblocks.graveless.client.gui.ui.Theme;
import com.breakinblocks.graveless.client.gui.ui.Ui;
import com.breakinblocks.graveless.net.NoticeKind;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;

public final class Notices {
    private static final int MAX_TEXT = 176;
    private static final int PADDING = 33;

    private Notices() {}

    public record Notice(NoticeKind kind, Component title, Component body) {
        public int width(int maxWidth) {
            Font font = Minecraft.getInstance().font;
            int text = Math.max(font.width(title), Math.min(MAX_TEXT, font.width(body)));
            return Math.min(maxWidth, Math.max(130, text + PADDING - 6));
        }

        public int height(int width) {
            return 20 + Minecraft.getInstance().font.split(body, width - 27).size() * 9;
        }

        public void draw(Ui ui, float x, float y, int width) {
            int height = height(width);
            int accent =
                    switch (kind) {
                        case INFO -> Theme.PRIMARY;
                        case SUCCESS -> Theme.POSITIVE;
                        case WARNING -> Theme.WARNING;
                        case MUTED -> Theme.DIM;
                        case ERROR -> Theme.NEGATIVE;
                    };
            String icon =
                    switch (kind) {
                        case INFO, MUTED -> "info";
                        case SUCCESS -> "check";
                        case WARNING -> "warning";
                        case ERROR -> "error";
                    };
            ui.shadow(x, y, width, height, Theme.PANEL, 3, 0x70000000);
            ui.glass(null, x, y, width, height, Theme.PANEL, Theme.POPOVER, Colors.multiplyAlpha(accent, 0.5f));
            ui.icon(icon, x + 7, y + (height - 8) / 2f, accent);
            ui.textFit(title, x + 21, y + 5, width - 27, Theme.TEXT);
            ui.paragraph(body, x + 21, y + 15, width - 27, Theme.DIM);
        }
    }

    public static void show(NoticeKind kind, Component title, Component body) {
        Minecraft minecraft = Minecraft.getInstance();
        Notice notice = new Notice(kind, title, body);
        if (minecraft.gui.screen() instanceof GraveBrowserScreen screen) {
            screen.addNotice(notice);
        } else {
            minecraft.gui.toastManager().addToast(new NoticeToast(notice));
        }
    }

    private static final class NoticeToast implements Toast {
        private static final long DURATION = 5000;
        private final Notice notice;
        private final int width;
        private final Ui ui = new Ui();
        private Visibility wanted = Visibility.SHOW;

        NoticeToast(Notice notice) {
            this.notice = notice;
            this.width = notice.width(210);
        }

        @Override
        public Visibility getWantedVisibility() {
            return wanted;
        }

        @Override
        public void update(ToastManager toasts, long visibleFor) {
            boolean browsing = Minecraft.getInstance().gui.screen() instanceof GraveBrowserScreen;
            wanted = !browsing && visibleFor < DURATION * toasts.getNotificationDisplayTimeMultiplier()
                    ? Visibility.SHOW
                    : Visibility.HIDE;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long visibleFor) {
            ui.begin(graphics, -1, -1);
            notice.draw(ui, 0, 5, width);
            ui.end();
        }

        @Override
        public float yPos(int firstSlotIndex) {
            return firstSlotIndex * 32;
        }

        @Override
        public int width() {
            return width + 5;
        }

        @Override
        public int height() {
            return notice.height(width) + 6;
        }
    }
}
