package com.crafterscr.fireworks.network;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.storage.DesignData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor -> cliente: abrir la caja de espectáculos. */
public record OpenShowPayload(BlockPos pos, Show show, boolean running) implements CustomPacketPayload {
    public static final Type<OpenShowPayload> TYPE = new Type<>(CraftersFireworks.id("open_show"));
    public static final StreamCodec<ByteBuf, OpenShowPayload> CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OpenShowPayload::pos, DesignData.SHOW_STREAM, OpenShowPayload::show, ByteBufCodecs.BOOL, OpenShowPayload::running, OpenShowPayload::new);

    @Override
    public Type<OpenShowPayload> type() { return TYPE; }
}
