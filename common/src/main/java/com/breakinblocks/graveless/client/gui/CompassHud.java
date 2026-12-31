package com.breakinblocks.graveless.client.gui;

import com.breakinblocks.graveless.client.GhostClientManager;
import com.breakinblocks.graveless.client.GhostEffects;
import com.breakinblocks.graveless.client.gui.ui.Theme;
import com.breakinblocks.graveless.client.gui.ui.Ui;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.phys.Vec3;

public final class CompassHud {
    private static final Ui UI = new Ui();

    private CompassHud() {}

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null
                || minecraft.gui.hud.isHidden()
                || minecraft.gui.screen() instanceof GraveBrowserScreen
                || minecraft.getDebugOverlay().showDebugScreen()
                || !GravelessConfig.CLIENT.showCompassDisplay.get()) {
            return;
        }
        ItemStack stack = heldCompass(player);
        LodestoneTracker tracker = stack.get(DataComponents.LODESTONE_TRACKER);
        if (tracker == null || tracker.target().isEmpty()) {
            return;
        }
        GlobalPos target = tracker.target().get();
        Component title;
        Component detail;
        if (!target.dimension().equals(player.level().dimension())) {
            title = GraveText.dimension(target.dimension().identifier());
            detail = Component.translatable("graveless.compass.other_dimension");
        } else {
            Vec3 center = Vec3.atCenterOf(target.pos());
            title = Component.translatable(
                    "graveless.menu.blocks", (int) player.position().distanceTo(center));
            detail = Component.translatable("graveless.compass." + GhostEffects.direction(player.position(), center));
            for (GhostClientManager.ClientGhost ghost : GhostClientManager.all()) {
                if (ghost.pos().equals(target.pos())) {
                    detail = Component.translatable("graveless.compass.with_items", detail, ghost.itemCount());
                    break;
                }
            }
        }
        Font font = minecraft.font;
        float width = 33 + Math.max(font.width(title), font.width(detail));
        UI.begin(graphics, -1, -1);
        UI.shadow(6, 6, width, 28, Theme.PANEL, 3, 0x70000000);
        UI.glass(null, 6, 6, width, 28, Theme.PANEL, Theme.POPOVER, Theme.BORDER);
        UI.item(stack, 11, 12, 16, false);
        UI.text(title, 33, 11, Theme.TEXT);
        UI.text(detail, 33, 21, Theme.DIM);
        UI.end();
    }

    private static ItemStack heldCompass(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        return main.is(ModItems.SPIRIT_COMPASS.get()) ? main : offhandCompass(player.getOffhandItem());
    }

    private static ItemStack offhandCompass(ItemStack stack) {
        return stack.is(ModItems.SPIRIT_COMPASS.get()) ? stack : ItemStack.EMPTY;
    }
}
