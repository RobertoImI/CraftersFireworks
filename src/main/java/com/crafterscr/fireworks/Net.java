package com.crafterscr.fireworks;

import com.crafterscr.fireworks.client.ShowScreen;
import com.crafterscr.fireworks.client.SkyRenderer;
import com.crafterscr.fireworks.core.Design;
import com.crafterscr.fireworks.core.Firework;
import com.crafterscr.fireworks.core.Show;
import com.crafterscr.fireworks.show.ShowBoxBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    private Net() { }

    /** Servidor -> cliente: aquí explota este diseño. */
    public record Explode(Firework design, double x, double y, double z, float yaw) implements CustomPacketPayload {
        public static final Type<Explode> TYPE = new Type<>(CraftersFireworks.id("explode"));
        public static final StreamCodec<ByteBuf, Explode> CODEC = StreamCodec.composite(
                DesignData.ANY_STREAM, Explode::design,
                ByteBufCodecs.DOUBLE, Explode::x, ByteBufCodecs.DOUBLE, Explode::y, ByteBufCodecs.DOUBLE, Explode::z,
                ByteBufCodecs.FLOAT, Explode::yaw, Explode::new);

        @Override
        public Type<Explode> type() { return TYPE; }
    }

    /** Cliente -> servidor: fabricar cohetes con este diseño. */
    public record Create(Firework design, int count) implements CustomPacketPayload {
        public static final Type<Create> TYPE = new Type<>(CraftersFireworks.id("create"));
        public static final StreamCodec<ByteBuf, Create> CODEC = StreamCodec.composite(
                DesignData.ANY_STREAM, Create::design, ByteBufCodecs.VAR_INT, Create::count, Create::new);

        @Override
        public Type<Create> type() { return TYPE; }
    }

    /** Servidor -> cliente: abrir la caja de espectáculos. */
    public record OpenShow(BlockPos pos, Show show, boolean running) implements CustomPacketPayload {
        public static final Type<OpenShow> TYPE = new Type<>(CraftersFireworks.id("open_show"));
        public static final StreamCodec<ByteBuf, OpenShow> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenShow::pos, DesignData.SHOW_STREAM, OpenShow::show, ByteBufCodecs.BOOL, OpenShow::running, OpenShow::new);

        @Override
        public Type<OpenShow> type() { return TYPE; }
    }

    /** Cliente -> servidor: guardar (0), guardar y comenzar (1) o guardar y detener (2). */
    public record SaveShow(BlockPos pos, Show show, int action) implements CustomPacketPayload {
        public static final Type<SaveShow> TYPE = new Type<>(CraftersFireworks.id("save_show"));
        public static final StreamCodec<ByteBuf, SaveShow> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, SaveShow::pos, DesignData.SHOW_PACKED, SaveShow::show, ByteBufCodecs.VAR_INT, SaveShow::action, SaveShow::new);

        @Override
        public Type<SaveShow> type() { return TYPE; }
    }

    private static void save(Player player, SaveShow p) {
        if (!player.isAlive() || player.distanceToSqr(p.pos().getX() + .5, p.pos().getY() + .5, p.pos().getZ() + .5) > 100) return;
        if (player.level().getBlockEntity(p.pos()) instanceof ShowBoxBlockEntity box && box.canEdit(player)) {
            box.setShow(p.show());
            if (p.action() == 1 && !box.start()) player.displayClientMessage(Component.translatable("crafters_fireworks.show.too_many"), true);
            if (p.action() == 2) box.stop();
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("3");
        r.playToClient(OpenShow.TYPE, OpenShow.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ShowScreen.open(p.pos(), p.show(), p.running())));
        r.playToServer(SaveShow.TYPE, SaveShow.CODEC, (p, ctx) -> ctx.enqueueWork(() -> save(ctx.player(), p)));
        r.playToClient(Explode.TYPE, Explode.CODEC, (p, ctx) -> ctx.enqueueWork(() -> SkyRenderer.explode(p.design(), p.x(), p.y(), p.z(), p.yaw())));
        r.playToServer(Create.TYPE, Create.CODEC, (p, ctx) -> ctx.enqueueWork(() -> create(ctx.player(), p)));
    }

    private static void create(Player player, Create p) {
        int count = Design.clamp(p.count(), 1, 64);
        if (player.isSpectator() || !player.isAlive() || p.design().isBlank()) return;
        if (!Costs.canPay(player, p.design(), count)) {
            player.displayClientMessage(Component.translatable("crafters_fireworks.missing"), true);
            return;
        }
        Costs.pay(player, p.design(), count);
        player.getInventory().placeItemBackInInventory(CraftersFireworks.product(p.design(), count));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.2F);
        player.displayClientMessage(Component.translatable("crafters_fireworks.created", count), true);
    }
}
