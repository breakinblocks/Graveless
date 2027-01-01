package com.breakinblocks.graveless.gametest;

import com.breakinblocks.graveless.config.GravelessConfig;
import com.breakinblocks.graveless.config.ServerSetting;
import com.breakinblocks.graveless.data.DeathRecord;
import com.breakinblocks.graveless.event.GraveMenuHandlers;
import com.breakinblocks.graveless.event.ServerSettingHandlers;
import com.breakinblocks.graveless.net.GravelessNetworking.GraveActionPayload;
import com.breakinblocks.graveless.net.GravelessNetworking.NoticePayload;
import com.breakinblocks.graveless.net.GravelessNetworking.ServerSettingPayload;
import com.breakinblocks.graveless.net.GravelessNetworking.ServerSettingsPayload;
import com.breakinblocks.graveless.net.NoticeKind;
import com.electronwill.nightconfig.core.file.FileWatcher;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.config.ModConfigs;

public final class SettingsTests {
    private static final ServerSetting SETTING = ServerSetting.WARD_DURATION;

    private SettingsTests() {}

    static void register(TestRegistrar tests) {
        tests.add("server_settings_are_refused_for_regular_players", SettingsTests::refusedForRegularPlayers);
        tests.add("server_settings_ignore_unknown_ids", SettingsTests::ignoresUnknownIds);
        tests.add("deleting_a_grave_sends_a_notice", SettingsTests::deletingSendsNotice);
        tests.addIsolated("server_settings_change_for_operators", SettingsTests::changeForOperators);
    }

    private static void refusedForRegularPlayers(GameTestHelper helper) {
        TestPlayer player = TestPlayer.join(helper);
        int before = SETTING.get();
        player.clearOutbound();
        change(player, SETTING.ordinal(), before + 7);
        Check.equal(helper, before, SETTING.get(), "ward duration after a regular player's request");
        Check.isTrue(
                helper,
                player.outbound(ServerSettingsPayload.class).isEmpty(),
                "a refused change should not be broadcast");
        helper.succeed();
    }

    private static void ignoresUnknownIds(GameTestHelper helper) {
        TestPlayer admin = TestPlayer.join(helper);
        admin.op();
        admin.clearOutbound();
        change(admin, -1, 1);
        change(admin, ServerSetting.values().length, 1);
        Check.isTrue(
                helper,
                admin.outbound(ServerSettingsPayload.class).isEmpty(),
                "an unknown setting should not be broadcast");
        helper.succeed();
    }

    private static void deletingSendsNotice(GameTestHelper helper) {
        TestPlayer owner = TestPlayer.join(helper);
        owner.give(0, new ItemStack(Items.DIAMOND, 4));
        owner.simulateDeath();
        DeathRecord record = owner.newestRecord();
        owner.clearOutbound();
        GraveMenuHandlers.handleAction(
                new GraveActionPayload(owner.id(), record.id(), GraveActionPayload.ACTION_DELETE), owner.context());
        List<NoticePayload> notices = owner.outbound(NoticePayload.class);
        Check.equal(helper, 1, notices.size(), "notices sent for a deleted grave");
        Check.equal(helper, NoticeKind.MUTED, notices.getFirst().kind(), "notice kind for a deleted grave");
        helper.succeed();
    }

    private static void changeForOperators(GameTestHelper helper) {
        TestPlayer admin = TestPlayer.join(helper);
        TestPlayer other = TestPlayer.join(helper);
        admin.op();
        int before = SETTING.get();
        Path file = ModConfigs.getFileMap().values().stream()
                .filter(config -> config.getSpec() == GravelessConfig.SERVER_SPEC)
                .findFirst()
                .orElseThrow()
                .getFullPath();
        FileWatcher.defaultInstance().removeWatch(file);
        TestCleanup.attach(helper).onFinish(() -> {
            SETTING.set(before);
            GravelessConfig.SERVER_SPEC.save();
        });
        other.clearOutbound();

        change(admin, SETTING.ordinal(), 45);
        Check.equal(helper, 45, SETTING.get(), "ward duration after an operator's change");
        List<ServerSettingsPayload> updates = other.outbound(ServerSettingsPayload.class);
        Check.equal(helper, 1, updates.size(), "setting updates sent to another player");
        Check.equal(helper, 45, (int) updates.getFirst().values().get(SETTING.ordinal()), "broadcast ward duration");

        Check.isTrue(
                helper, read(helper, file).contains("protection_duration = 45"), "the change is saved to the file");

        change(admin, SETTING.ordinal(), Integer.MAX_VALUE);
        Check.equal(helper, 600, SETTING.get(), "ward duration above the allowed range");
        change(admin, SETTING.ordinal(), Integer.MIN_VALUE);
        Check.equal(helper, 5, SETTING.get(), "ward duration below the allowed range");

        ServerSetting flag = ServerSetting.LINE_OF_SIGHT;
        Check.equal(helper, 1, flag.clamp(9), "a flag clamps to on");
        Check.equal(helper, 0, flag.clamp(0), "a flag clamps to off");
        helper.succeed();
    }

    private static String read(GameTestHelper helper, Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            helper.fail("could not read " + file + ": " + e.getMessage());
            return "";
        }
    }

    private static void change(TestPlayer player, int setting, int value) {
        ServerSettingHandlers.handleChange(new ServerSettingPayload(setting, value), player.context());
    }
}
