package com.breakinblocks.graveless.config;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;

public enum GraveAppearance {
    SPIRIT(1.3),
    HEADSTONE(0.5),
    LEDGER(0.375),
    CROSS(0.625);

    public final double targetHeight;

    GraveAppearance(double targetHeight) {
        this.targetHeight = targetHeight;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public double baseY(BlockGetter level, BlockPos pos) {
        if (this == SPIRIT) {
            return pos.getY();
        }
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return pos.getY() + Math.max(0, shape.max(Direction.Axis.Y, 0.5, 0.5));
    }
}
