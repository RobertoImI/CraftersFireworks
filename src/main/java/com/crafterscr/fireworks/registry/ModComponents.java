package com.crafterscr.fireworks.registry;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.storage.DesignData;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Datos que guardan los objetos: el diseño de un cohete o el programa de una caja. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CraftersFireworks.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Design>> DESIGN = COMPONENTS.registerComponentType("design",
            b -> b.persistent(DesignData.CODEC).networkSynchronized(DesignData.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Shell>> SHELL = COMPONENTS.registerComponentType("shell",
            b -> b.persistent(DesignData.SHELL_CODEC).networkSynchronized(DesignData.SHELL_STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Ground>> GROUND = COMPONENTS.registerComponentType("ground",
            b -> b.persistent(DesignData.GROUND_CODEC).networkSynchronized(DesignData.GROUND_STREAM));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Show>> SHOW = COMPONENTS.registerComponentType("show",
            b -> b.persistent(DesignData.SHOW_CODEC).networkSynchronized(DesignData.SHOW_STREAM));

    private ModComponents() { }
}
