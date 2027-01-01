package com.crafterscr.fireworks.network;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.storage.DesignData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente -> servidor: guardar (0), guardar y comenzar (1) o guardar y detener (2). */
public record SaveShowPayload(BlockPos pos, Show show, int action) implements CustomPacketPayload {
    public static final Type<SaveShowPayload> TYPE = new Type<>(CraftersFireworks.id("save_show"));
    public static final StreamCodec<ByteBuf, SaveShowPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SaveShowPayload::pos, DesignData.SHOW_PACKED, SaveShowPayload::show, ByteBufCodecs.VAR_INT, SaveShowPayload::action, SaveShowPayload::new);

    @Override
    public Type<SaveShowPayload> type() { return TYPE; }
}
