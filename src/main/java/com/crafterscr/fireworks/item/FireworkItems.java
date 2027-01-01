package com.crafterscr.fireworks.item;

import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.registry.ModComponents;
import com.crafterscr.fireworks.registry.ModItems;
import com.crafterscr.fireworks.util.VanillaFireworks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Crea los objetos del mod y lee el fuego artificial que llevan dentro. */
public final class FireworkItems {
    private FireworkItems() { }

    public static ItemStack box(Show show, String name) {
        ItemStack stack = new ItemStack(ModItems.SHOW_BOX.get());
        stack.set(ModComponents.SHOW.get(), show);
        stack.set(DataComponents.ITEM_NAME, Component.translatable("crafters_fireworks.box." + name));
        return stack;
    }

    /** Cohete del mod con cualquier fuego artificial dentro. */
    public static ItemStack rocket(Firework f, int count) {
        ItemStack stack = new ItemStack(f instanceof Ground ? ModItems.GROUND.get() : ModItems.ROCKET.get(), count);
        switch (f) {
            case Design d -> stack.set(ModComponents.DESIGN.get(), d);
            case Shell s -> stack.set(ModComponents.SHELL.get(), s);
            case Ground g -> stack.set(ModComponents.GROUND.get(), g);
        }
        return stack;
    }

    /** Lo que recibe el jugador: los normales de tamaño 1 son cohetes de Minecraft auténticos. */
    public static ItemStack product(Firework f, int count) {
        if (!(f instanceof Shell s) || s.size() > 1) return rocket(f, count);
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET, count);
        stack.set(DataComponents.FIREWORKS, VanillaFireworks.toFireworks(s));
        return stack;
    }

    public static boolean isFirework(ItemStack stack) {
        if (stack.is(ModItems.ROCKET.get()) || stack.is(ModItems.GROUND.get())) return true;
        var f = stack.get(DataComponents.FIREWORKS);
        return stack.is(Items.FIREWORK_ROCKET) && f != null && !f.explosions().isEmpty();
    }

    public static Firework fireworkOf(ItemStack stack) {
        if (stack.is(ModItems.GROUND.get())) return stack.getOrDefault(ModComponents.GROUND.get(), Ground.preset(Ground.FOUNTAIN));
        Shell shell = stack.get(ModComponents.SHELL.get());
        if (shell != null) return shell;
        var f = stack.get(DataComponents.FIREWORKS);
        if (stack.is(Items.FIREWORK_ROCKET) && f != null && !f.explosions().isEmpty()) return VanillaFireworks.fromFireworks(f);
        return stack.getOrDefault(ModComponents.DESIGN.get(), Design.welcome());
    }
}
