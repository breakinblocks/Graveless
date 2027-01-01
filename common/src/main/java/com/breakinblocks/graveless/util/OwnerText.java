package com.breakinblocks.graveless.util;

import java.util.UUID;
import net.minecraft.network.chat.Component;

public final class OwnerText {
    private OwnerText() {}

    public static Component title(String key, UUID ownerId, String ownerName, UUID viewerId) {
        if (ownerId.equals(viewerId)) {
            return Component.translatable(key);
        }
        return ownerName.isBlank()
                ? Component.translatable(key + ".unknown")
                : Component.translatable(key + ".other", ownerName);
    }
}
