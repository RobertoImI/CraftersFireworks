package com.crafterscr.fireworks.client;

import com.crafterscr.fireworks.CraftersFireworks;
import com.crafterscr.fireworks.client.gui.DesignerScreen;
import com.crafterscr.fireworks.client.render.SkyRenderer;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.item.FireworkItems;
import com.crafterscr.fireworks.registry.ModEntities;
import com.crafterscr.fireworks.registry.ModItems;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ClampedItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = CraftersFireworks.MODID, dist = Dist.CLIENT)
public class ClientInit {
    private static final KeyMapping OPEN = new KeyMapping("key.crafters_fireworks.open", GLFW.GLFW_KEY_H, "key.categories.crafters_fireworks");

    public ClientInit(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new ConfigurationScreen(mod, parent));
        bus.addListener(this::keys);
        bus.addListener(this::renderers);
        bus.addListener(this::icons);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(SkyRenderer::render);
    }

    private void keys(RegisterKeyMappingsEvent event) { event.register(OPEN); }

    /** El icono depende de lo que lleva dentro: chispas, humo, drones o confeti. Los modelos eligen la imagen según este número. */
    private void icons(FMLClientSetupEvent event) {
        ClampedItemPropertyFunction look = (stack, level, holder, seed) -> {
            Firework f = FireworkItems.fireworkOf(stack);
            if (f.smoke()) return .5F;
            return f instanceof Design d && d.drones() || f instanceof Ground g && g.type() == Ground.CONFETTI ? 1F : 0F;
        };
        event.enqueueWork(() -> {
            ItemProperties.register(ModItems.ROCKET.get(), CraftersFireworks.id("look"), look);
            ItemProperties.register(ModItems.GROUND.get(), CraftersFireworks.id("look"), look);
        });
    }

    private void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TEXT_ROCKET.get(), ThrownItemRenderer::new);
    }

    private void tick(ClientTickEvent.Post event) {
        SkyRenderer.tick();
        while (OPEN.consumeClick())
            if (Minecraft.getInstance().screen == null && Minecraft.getInstance().player != null) DesignerScreen.open(null);
    }
}
