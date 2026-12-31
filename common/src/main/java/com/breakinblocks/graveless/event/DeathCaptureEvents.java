package com.breakinblocks.graveless.event;

import com.breakinblocks.graveless.Graveless;
import com.breakinblocks.graveless.capture.InventoryHook;
import com.breakinblocks.graveless.capture.InventoryHooks;
import com.breakinblocks.graveless.capture.VanillaInventoryHook;
import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.data.CapturedEntry;
import com.breakinblocks.graveless.data.DeathRecord;
import com.breakinblocks.graveless.data.GraveProfile;
import com.breakinblocks.graveless.data.GraveStore;
import com.breakinblocks.graveless.net.GravelessNetworking;
import com.breakinblocks.graveless.net.GravelessNetworking.GraveAppearanceHintPayload;
import com.breakinblocks.graveless.net.NoticeKind;
import com.breakinblocks.graveless.platform.Services;
import com.breakinblocks.graveless.registry.ModDataComponents;
import com.breakinblocks.graveless.registry.ModItems;
import com.breakinblocks.graveless.util.GraveBackups;
import com.breakinblocks.graveless.util.SpiritCompassManager;
import com.breakinblocks.graveless.util.XpMath;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;

public class DeathCaptureEvents {
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(
            ServerPlayer player, DeathRecord record, Inventory inventory, Map<ItemStack, Integer> slots) {}

    public static void onDeath(ServerPlayer player, DamageSource source) {
        if (Services.PLATFORM.isFakePlayer(player)) {
            return;
        }
        if (player.isSpectator() || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!GravelessConfig.SERVER.enabled.get()) {
            return;
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        GraveProfile profile = GraveStore.get(level.getServer()).profile(player.getUUID());
        if (!profile.isEnabled()) {
            return;
        }

        for (InventoryHook hook : InventoryHooks.all()) {
            try {
                hook.prepareDrops(player, source);
            } catch (Exception e) {
                Graveless.LOGGER.error(
                        "Inventory hook {} failed during drop preparation for {}",
                        hook.id(),
                        player.getName().getString(),
                        e);
            }
        }
        List<CapturedEntry> entries = new ArrayList<>();
        for (InventoryHook hook : InventoryHooks.all()) {
            try {
                entries.addAll(hook.capture(player, source));
            } catch (Exception e) {
                Graveless.LOGGER.error(
                        "Inventory hook {} failed during capture for {}",
                        hook.id(),
                        player.getName().getString(),
                        e);
            }
        }

        long xp = XpMath.totalPoints(player.experienceLevel, player.experienceProgress);
        player.experienceLevel = 0;
        player.experienceProgress = 0.0F;
        player.totalExperience = 0;

        DeathRecord record = new DeathRecord(
                UUID.randomUUID(),
                GlobalPos.of(level.dimension(), player.blockPosition()),
                level.getGameTime(),
                System.currentTimeMillis(),
                source.getLocalizedDeathMessage(player).getString(),
                xp,
                entries);
        Inventory inventory = player.getInventory();
        PENDING.put(
                player.getUUID(), new Pending(player, record, inventory, VanillaInventoryHook.pendingSlots(inventory)));
        Services.NETWORK.sendToPlayer(player, GraveAppearanceHintPayload.INSTANCE);
    }

    public static boolean hasPending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    public static int modifyDroppedXp(ServerPlayer player, int amount) {
        return hasPending(player) ? 0 : amount;
    }

    public static boolean captureDrop(ServerPlayer player, ItemStack stack) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) {
            return false;
        }
        if (stack.isEmpty() || stack.is(ModItems.SPIRIT_COMPASS.get())) {
            return false;
        }
        for (InventoryHook hook : InventoryHooks.all()) {
            CapturedEntry entry = hook.dropEntry(player, stack);
            if (entry != null) {
                return captureDrop(player, entry.withStack(stack));
            }
        }
        DeathRecord record = pending.record();
        Integer slot = pending.slots().remove(stack);
        ItemStack copy = stack.copy();
        ModDataComponents.CurioSlot curioTag = copy.remove(ModDataComponents.CURIO_SLOT.get());
        if (curioTag != null) {
            record.entries()
                    .add(new CapturedEntry(
                            "curios",
                            curioTag.cosmetic() ? curioTag.type() + "#cosmetic" : curioTag.type(),
                            curioTag.index(),
                            copy));
        } else if (slot != null) {
            record.entries().add(new CapturedEntry(VanillaInventoryHook.ID, "", slot, copy));
        } else {
            record.entries().add(CapturedEntry.loose(copy));
        }
        return true;
    }

    public static boolean captureDrop(ServerPlayer player, CapturedEntry entry) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null || entry.stack().isEmpty() || entry.stack().is(ModItems.SPIRIT_COMPASS.get())) {
            return false;
        }
        ItemStack copy = entry.stack().copy();
        copy.remove(ModDataComponents.CURIO_SLOT.get());
        pending.record().entries().add(entry.withStack(copy));
        return true;
    }

    public static void finishDrops(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        try {
            if (pending != null) {
                finalizeRecord(player, pending.record());
            }
        } finally {
            cleanupHooks(player);
        }
    }

    public static void onServerTickEnd() {
        if (PENDING.isEmpty()) {
            return;
        }
        for (Pending pending : List.copyOf(PENDING.values())) {
            rescuePending(pending.player(), "end of tick");
            cleanupHooks(pending.player());
        }
    }

    public static void onLogout(ServerPlayer player) {
        rescuePending(player, "logout");
        cleanupHooks(player);
    }

    public static void rescuePending(ServerPlayer player, String reason) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) {
            return;
        }
        DeathRecord record = pending.record();
        pending.slots().forEach((stack, slot) -> {
            if (!stack.isEmpty() && pending.inventory().getItem(slot) == stack) {
                pending.inventory().setItem(slot, ItemStack.EMPTY);
                record.entries().add(new CapturedEntry(VanillaInventoryHook.ID, "", slot, stack));
            }
        });
        Graveless.LOGGER.warn(
                "Drop capture for {} never completed ({}); saving {} item(s) taken at death",
                player.getName().getString(),
                reason,
                record.itemCount());
        try {
            finalizeRecord(player, record);
        } catch (Exception e) {
            Graveless.LOGGER.error(
                    "Failed to save the rescued grave for {}", player.getName().getString(), e);
        }
    }

    private static void cleanupHooks(ServerPlayer player) {
        for (InventoryHook hook : InventoryHooks.all()) {
            try {
                hook.finishDrops(player);
            } catch (Exception e) {
                Graveless.LOGGER.error(
                        "Inventory hook {} failed cleaning up death for {}", hook.id(), player.getUUID(), e);
            }
        }
    }

    public static void onRespawn(ServerPlayer player) {
        rescuePending(player, "respawn");
        if (!Services.PLATFORM.isFakePlayer(player)) {
            SpiritCompassManager.giveIfMissing(player);
        }
    }

    public static void onLogin(ServerPlayer player) {
        if (!Services.PLATFORM.isFakePlayer(player)) {
            SpiritCompassManager.refresh(player);
        }
    }

    private static void finalizeRecord(ServerPlayer player, DeathRecord record) {
        List<CapturedEntry> sanitized = CapturedEntry.sanitize(record.entries());
        record.entries().clear();
        record.entries().addAll(sanitized);
        if (record.isEmpty()) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        record.setTerrain(GraveMenuHandlers.captureTerrainSnapshot(server, record));
        GraveStore store = GraveStore.get(server);
        GraveProfile profile = store.profile(player.getUUID());
        profile.records().add(record);
        profile.trimRecords(GravelessConfig.SERVER.maxRecordsPerPlayer.get());
        store.setDirty();
        GraveBackups.write(server, player.getUUID(), record);

        BlockPos pos = record.pos().pos();
        player.sendSystemMessage(Component.translatable(
                        "graveless.death.saved",
                        record.itemCount(),
                        pos.getX(),
                        pos.getY(),
                        pos.getZ(),
                        record.pos().dimension().location().toString())
                .withStyle(ChatFormatting.AQUA));
        GravelessNetworking.notify(
                player,
                NoticeKind.INFO,
                Component.translatable("graveless.notice.saved"),
                Component.translatable(
                        "graveless.notice.saved.body", record.itemCount(), pos.getX(), pos.getY(), pos.getZ()));
        player.level().playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
    }
}
