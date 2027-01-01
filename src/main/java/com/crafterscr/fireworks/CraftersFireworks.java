package com.crafterscr.fireworks;

import com.crafterscr.fireworks.item.RocketDispenserBehavior;
import com.crafterscr.fireworks.network.ModNetwork;
import com.crafterscr.fireworks.registry.ModBlocks;
import com.crafterscr.fireworks.registry.ModComponents;
import com.crafterscr.fireworks.registry.ModEntities;
import com.crafterscr.fireworks.registry.ModItems;
import com.crafterscr.fireworks.registry.ModTabs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(CraftersFireworks.MODID)
public class CraftersFireworks {
    public static final String MODID = "crafters_fireworks";

    public CraftersFireworks(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT);
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER);
        ModBlocks.BLOCKS.register(bus);
        ModBlocks.BLOCK_ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        ModComponents.COMPONENTS.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModTabs.TABS.register(bus);
        bus.addListener(ModNetwork::register);
        bus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            DispenserBlock.registerBehavior(ModItems.ROCKET.get(), new RocketDispenserBehavior());
            DispenserBlock.registerBehavior(ModItems.GROUND.get(), new RocketDispenserBehavior());
        });
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
