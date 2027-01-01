package com.crafterscr.fireworks.network;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.storage.DesignData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente -> servidor: fabricar cohetes con este diseño. */
public record CreateRocketPayload(Firework design, int count) implements CustomPacketPayload {
    public static final Type<CreateRocketPayload> TYPE = new Type<>(CraftersFireworks.id("create"));
    public static final StreamCodec<ByteBuf, CreateRocketPayload> CODEC = StreamCodec.composite(
            DesignData.ANY_STREAM, CreateRocketPayload::design, ByteBufCodecs.VAR_INT, CreateRocketPayload::count, CreateRocketPayload::new);

    @Override
    public Type<CreateRocketPayload> type() { return TYPE; }
}
