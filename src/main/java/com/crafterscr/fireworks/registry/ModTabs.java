package com.crafterscr.fireworks.registry;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Art;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.item.FireworkItems;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CraftersFireworks.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.crafters_fireworks"))
            .icon(() -> new ItemStack(ModItems.ROCKET.get()))
            .displayItems((params, out) -> {
                out.accept(ModItems.DESIGNER.get());
                out.accept(ModItems.SHOW_BOX.get());
                out.accept(FireworkItems.box(Show.example(), "example"));
                out.accept(FireworkItems.box(Show.day(), "example_day"));
                for (Firework f : List.of(Design.welcome(), Design.congrats(), Design.crafters(), Design.party(), Design.drawing(Art.flower(), 20, Design.NONE), Shell.star(), Shell.creeper(), Shell.grand(), Shell.willow(), Shell.palm(), Shell.crossette(), Shell.thunder(), Shell.smokeBall(), Shell.bees(), Design.droneShow(), Design.smokeText(), Design.smokeArt(Art.sun(), 24, Design.RISE, 5),
                        Ground.preset(0), Ground.preset(1), Ground.preset(2), Ground.preset(3), Ground.preset(4),
                        Ground.preset(5), Ground.preset(6), Ground.preset(7), Ground.preset(Ground.CONFETTI))) out.accept(FireworkItems.rocket(f, 1));
            }).build());

    private ModTabs() { }
}
