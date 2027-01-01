package com.crafterscr.fireworks.network;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.storage.DesignData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor -> cliente: aquí explota este diseño. */
public record ExplodePayload(Firework design, double x, double y, double z, float yaw, Link link) implements CustomPacketPayload {
    /**
     * Para los drones: group = con qué drones sigue (0 = con los que haya cerca);
     * stay = ticks que deben esperar arriba porque viene otra figura.
     */
    public record Link(int group, int stay) {
        public static final Link NONE = new Link(0, 0);
        public static final StreamCodec<ByteBuf, Link> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Link::group, ByteBufCodecs.VAR_INT, Link::stay, Link::new);
    }

    public static final Type<ExplodePayload> TYPE = new Type<>(CraftersFireworks.id("explode"));
    public static final StreamCodec<ByteBuf, ExplodePayload> CODEC = StreamCodec.composite(
            DesignData.ANY_STREAM, ExplodePayload::design,
            ByteBufCodecs.DOUBLE, ExplodePayload::x, ByteBufCodecs.DOUBLE, ExplodePayload::y, ByteBufCodecs.DOUBLE, ExplodePayload::z,
            ByteBufCodecs.FLOAT, ExplodePayload::yaw, Link.CODEC, ExplodePayload::link, ExplodePayload::new);

    @Override
    public Type<ExplodePayload> type() { return TYPE; }
}
