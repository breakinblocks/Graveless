package com.breakinblocks.graveless.config;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;

public enum ServerSetting {
    ENABLED("enabled", GravelessConfig.SERVER.enabled),
    MAX_RECORDS("max_records_per_player", GravelessConfig.SERVER.maxRecordsPerPlayer),
    MAX_BACKUPS("max_backups_per_player", GravelessConfig.SERVER.maxBackupsPerPlayer),
    VISIBILITY_RADIUS("visibility_radius", GravelessConfig.SERVER.visibilityRadius),
    CLAIM_RANGE("claim_range", GravelessConfig.SERVER.claimRange),
    LINE_OF_SIGHT("require_line_of_sight", GravelessConfig.SERVER.requireLineOfSight),
    WARD_ENABLED("protection_enabled", GravelessConfig.SERVER.protectionEnabled),
    WARD_RANGE("protection_range", GravelessConfig.SERVER.protectionRange),
    WARD_DURATION("protection_duration", GravelessConfig.SERVER.protectionDuration),
    WARD_LINGER("protection_linger", GravelessConfig.SERVER.protectionLinger);

    private final String key;
    private final ModConfigSpec.BooleanValue flag;
    private final ModConfigSpec.IntValue number;

    ServerSetting(String key, ModConfigSpec.BooleanValue flag) {
        this.key = key;
        this.flag = flag;
        this.number = null;
    }

    ServerSetting(String key, ModConfigSpec.IntValue number) {
        this.key = key;
        this.flag = null;
        this.number = number;
    }

    public String key() {
        return key;
    }

    public boolean isFlag() {
        return flag != null;
    }

    public int get() {
        return flag != null ? (flag.get() ? 1 : 0) : number.get();
    }

    public int clamp(int value) {
        if (flag != null) {
            return value == 0 ? 0 : 1;
        }
        ModConfigSpec.Range<Integer> range = number.getSpec().getRange();
        return Mth.clamp(value, range.getMin(), range.getMax());
    }

    public void set(int value) {
        int clamped = clamp(value);
        if (flag != null) {
            flag.set(clamped != 0);
        } else {
            number.set(clamped);
        }
    }

    public static ServerSetting byId(int id) {
        ServerSetting[] settings = values();
        return id < 0 || id >= settings.length ? null : settings[id];
    }

    public static List<Integer> snapshot() {
        List<Integer> values = new ArrayList<>();
        for (ServerSetting setting : values()) {
            values.add(setting.get());
        }
        return values;
    }

    public static void apply(List<Integer> values) {
        ServerSetting[] settings = values();
        for (int i = 0; i < settings.length && i < values.size(); i++) {
            settings[i].set(values.get(i));
        }
    }
}
