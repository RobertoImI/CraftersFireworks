package com.crafterscr.fireworks.client.render;

import com.crafterscr.fireworks.firework.animation.ShellBurst;
import java.lang.reflect.Field;
import net.minecraft.client.particle.FireworkParticles;

/** Toma la figura del creeper de las coordenadas que usa el propio Minecraft en sus fuegos artificiales. */
public final class CreeperFace {
    private static boolean tried;

    private CreeperFace() { }

    public static void load() {
        if (tried) return;
        tried = true;
        try {
            Field f = FireworkParticles.Starter.class.getDeclaredField("CREEPER_PARTICLE_COORDS");
            f.setAccessible(true);
            ShellBurst.setFace((double[][]) f.get(null));
        } catch (ReflectiveOperationException | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("CraftersFireworks").warn("No se pudo leer la figura del creeper; se usará una esfera", e);
        }
    }
}
