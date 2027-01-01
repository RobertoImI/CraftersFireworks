package com.crafterscr.fireworks.network;

import com.crafterscr.fireworks.block.ShowBoxBlockEntity;
import com.crafterscr.fireworks.client.gui.ShowScreen;
import com.crafterscr.fireworks.client.render.SkyRenderer;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.item.FireworkItems;
import com.crafterscr.fireworks.util.Costs;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registra los mensajes entre el servidor y los jugadores, y atiende los que llegan al servidor. */
public final class ModNetwork {
    private ModNetwork() { }

    private static void save(Player player, SaveShowPayload p) {
        if (!player.isAlive() || player.distanceToSqr(p.pos().getX() + .5, p.pos().getY() + .5, p.pos().getZ() + .5) > 100) return;
        if (player.level().getBlockEntity(p.pos()) instanceof ShowBoxBlockEntity box && box.canEdit(player)) {
            box.setShow(p.show());
            if (p.action() == 1 && !box.start()) player.displayClientMessage(Component.translatable("crafters_fireworks.show.too_many"), true);
            if (p.action() == 2) box.stop();
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("7");
        r.playToClient(OpenShowPayload.TYPE, OpenShowPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> ShowScreen.open(p.pos(), p.show(), p.running())));
        r.playToServer(SaveShowPayload.TYPE, SaveShowPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> save(ctx.player(), p)));
        r.playToClient(ExplodePayload.TYPE, ExplodePayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> SkyRenderer.explode(p.design(), p.x(), p.y(), p.z(), p.yaw(), p.link())));
        r.playToServer(CreateRocketPayload.TYPE, CreateRocketPayload.CODEC, (p, ctx) -> ctx.enqueueWork(() -> create(ctx.player(), p)));
    }

    private static void create(Player player, CreateRocketPayload p) {
        int count = Design.clamp(p.count(), 1, 64);
        if (player.isSpectator() || !player.isAlive() || p.design().isBlank()) return;
        if (!Costs.canPay(player, p.design(), count)) {
            player.displayClientMessage(Component.translatable("crafters_fireworks.missing"), true);
            return;
        }
        Costs.pay(player, p.design(), count);
        player.getInventory().placeItemBackInInventory(FireworkItems.product(p.design(), count));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.2F);
        player.displayClientMessage(Component.translatable("crafters_fireworks.created", count), true);
    }
}
