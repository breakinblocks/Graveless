package com.breakinblocks.graveless.event;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.config.ServerSetting;
import com.breakinblocks.graveless.net.GravelessNetworking;
import com.breakinblocks.graveless.platform.PayloadContext;
import com.breakinblocks.graveless.platform.Services;
import net.minecraft.server.level.ServerPlayer;

public final class ServerSettingHandlers {
    private ServerSettingHandlers() {}

    public static void handleChange(GravelessNetworking.ServerSettingPayload payload, PayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerSetting setting = ServerSetting.byId(payload.setting());
            if (setting == null || !GraveMenuHandlers.isAdmin(player)) {
                return;
            }
            int value = setting.clamp(payload.value());
            if (value != setting.get()) {
                setting.set(value);
                GravelessConfig.SERVER_SPEC.save();
                Graveless.LOGGER.info("{} set {} to {}", player.getName().getString(), setting.key(), value);
            }
            GravelessNetworking.ServerSettingsPayload update =
                    new GravelessNetworking.ServerSettingsPayload(ServerSetting.snapshot());
            for (ServerPlayer online :
                    player.level().getServer().getPlayerList().getPlayers()) {
                Services.NETWORK.sendToPlayer(online, update);
            }
        });
    }
}
