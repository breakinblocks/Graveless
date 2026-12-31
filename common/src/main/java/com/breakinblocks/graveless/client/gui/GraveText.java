package com.breakinblocks.graveless.client.gui;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class GraveText {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private GraveText() {}

    public static Component timestamp(long epochMillis, long gameTime) {
        if (epochMillis > 0) {
            return Component.literal(
                    DATE_FORMAT.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())));
        }
        return Component.translatable("graveless.menu.day", gameTime / 24000L);
    }

    public static Component ago(long epochMillis, long gameTime) {
        if (epochMillis <= 0) {
            return timestamp(epochMillis, gameTime);
        }
        Duration age = Duration.between(Instant.ofEpochMilli(epochMillis), Instant.now());
        if (age.toMinutes() < 1) {
            return Component.translatable("graveless.time.now");
        }
        if (age.toHours() < 1) {
            return Component.translatable("graveless.time.minutes", age.toMinutes());
        }
        if (age.toDays() < 1) {
            return age.toHours() == 1
                    ? Component.translatable("graveless.time.hour")
                    : Component.translatable("graveless.time.hours", age.toHours());
        }
        return age.toDays() == 1
                ? Component.translatable("graveless.time.day")
                : Component.translatable("graveless.time.days", age.toDays());
    }

    public static Component position(BlockPos pos) {
        return Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    public static Component cause(String cause, String ownerName) {
        String text = cause;
        if (!ownerName.isEmpty() && text.startsWith(ownerName + " ")) {
            text = text.substring(ownerName.length() + 1);
        }
        return Component.literal(text.isEmpty() ? cause : Character.toUpperCase(text.charAt(0)) + text.substring(1));
    }

    public static Component dimension(ResourceLocation dimension) {
        StringBuilder pretty = new StringBuilder();
        for (String part : dimension.getPath().split("_")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!pretty.isEmpty()) {
                pretty.append(' ');
            }
            pretty.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return Component.translatableWithFallback(
                "dimension." + dimension.getNamespace() + "." + dimension.getPath(), pretty.toString());
    }
}
