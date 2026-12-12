package com.breakinblocks.graveless.client;

import com.breakinblocks.graveless.config.GraveAppearance;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

public final class GraveAppearanceCommand {
    private static final String COMMAND = "gravelessappearance";

    private GraveAppearanceCommand() {}

    public static <S> void register(CommandDispatcher<S> dispatcher) {
        var root = LiteralArgumentBuilder.<S>literal(COMMAND)
                .executes(context -> showSelection(GravelessConfig.CLIENT.graveAppearance.get()));
        for (GraveAppearance appearance : GraveAppearance.values()) {
            root.then(LiteralArgumentBuilder.<S>literal(appearance.id()).executes(context -> {
                GravelessConfig.CLIENT.graveAppearance.set(appearance);
                GravelessConfig.CLIENT.graveAppearance.save();
                return showSelection(appearance);
            }));
        }
        dispatcher.register(root);
    }

    static void showHintOnce() {
        var showHint = GravelessConfig.CLIENT.showGraveAppearanceHint;
        if (!showHint.get()) {
            return;
        }
        var command = Component.literal("/" + COMMAND)
                .withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent.SuggestCommand("/" + COMMAND + " ")));
        Minecraft.getInstance()
                .getChatListener()
                .handleSystemMessage(Component.translatable("graveless.appearance.hint", command), false);
        showHint.set(false);
        showHint.save();
    }

    private static int showSelection(GraveAppearance appearance) {
        Minecraft.getInstance()
                .getChatListener()
                .handleSystemMessage(
                        Component.translatable(
                                "graveless.appearance.current",
                                Component.translatable("graveless.appearance." + appearance.id())),
                        false);
        return 1;
    }
}
