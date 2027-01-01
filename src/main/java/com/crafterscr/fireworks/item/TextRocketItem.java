package com.crafterscr.fireworks.item;

import com.crafterscr.fireworks.client.gui.DesignerScreen;
import com.crafterscr.fireworks.entity.TextRocketEntity;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class TextRocketItem extends Item {
    public TextRocketItem(Properties properties) { super(properties); }

    /** Sobre un bloque: sube recto desde ahí. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player != null && player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            Vec3 at = ctx.getClickLocation();
            var n = ctx.getClickedFace();
            TextRocketEntity.launch(level, FireworkItems.fireworkOf(ctx.getItemInHand()), at.x + n.getStepX() * .2, at.y + n.getStepY() * .2, at.z + n.getStepZ() * .2, ctx.getRotation(), 0, 0);
            ctx.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Al aire: vuela hacia adelante para que el texto quede frente al jugador. Agachado: abre el diseñador. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive()) {
            if (level.isClientSide) DesignerScreen.open(FireworkItems.fireworkOf(stack));
        } else if (!level.isClientSide) {
            Firework f = FireworkItems.fireworkOf(stack);
            float wide = 12;
            if (f instanceof Design d) {
                if (!d.art().isEmpty()) wide = Math.max(wide, d.artSize() * 1.3F);
                for (String s : d.lines()) wide = Math.max(wide, s.length() * d.size() * .62F);
            }
            else if (f instanceof Shell s) wide = s.size() * 12;
            // Los de suelo se encienden unos pasos adelante
            float forward = f instanceof Ground g ? Math.max(5, g.width() * .6F) : Math.max(16, Math.min(70, wide));
            TextRocketEntity.launch(level, f, player.getX(), !f.launched() ? player.getY() : player.getEyeY() + .2, player.getZ(), player.getYRot(), forward, 0);
            stack.consume(1, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        Firework f = FireworkItems.fireworkOf(stack);
        if (f instanceof Ground g) return Component.translatable("crafters_fireworks.ground.type." + g.type());
        if (f instanceof Shell s) return Component.translatable("crafters_fireworks.rocket.normal", s.size());
        String title = f.title();
        if (title.isBlank() && f instanceof Design d && d.style() == Design.FIRE && !d.art().isEmpty()) return Component.translatable("crafters_fireworks.rocket.art");
        if (f instanceof Design d && d.drones()) return Component.translatable("crafters_fireworks.rocket.drones", title);
        if (f instanceof Design d && d.smoke()) return title.isBlank() ? Component.translatable("crafters_fireworks.rocket.smoke_art") : Component.translatable("crafters_fireworks.rocket.smoke", title);
        return title.isBlank() ? super.getName(stack) : Component.translatable("crafters_fireworks.rocket.named", title);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Firework f = FireworkItems.fireworkOf(stack);
        if (f instanceof Shell s)
            for (Shell.Star st : s.stars()) tooltip.add(Component.translatable("crafters_fireworks.shape." + st.shape()).withStyle(y -> y.withColor(Shell.DYES[st.colors().get(0)])));
        if (f instanceof Design d) for (int i = 0; i < Design.MAX_LINES; i++) {
            int color = d.colors().get(i);
            if (!d.lines().get(i).isBlank()) tooltip.add(Component.literal(d.lines().get(i)).withStyle(s -> s.withColor(color)));
        }
        if (f instanceof Ground g) tooltip.add(Component.translatable("crafters_fireworks.ground.info", g.height(), g.width(), g.seconds()).withStyle(s -> s.withColor(g.color())));
        else tooltip.add(Component.translatable("crafters_fireworks.rocket.info", f.height()).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("crafters_fireworks.rocket.tip").withStyle(ChatFormatting.GRAY));
    }
}
