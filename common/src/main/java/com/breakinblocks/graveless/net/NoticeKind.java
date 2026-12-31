package com.breakinblocks.graveless.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;

public enum NoticeKind {
    INFO,
    SUCCESS,
    WARNING,
    MUTED,
    ERROR;

    public static final StreamCodec<ByteBuf, NoticeKind> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(NoticeKind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), NoticeKind::ordinal);
}
