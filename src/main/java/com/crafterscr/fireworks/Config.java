package com.crafterscr.fireworks;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Ajustes del mod: calidad para cada jugador y límites para el servidor. */
public final class Config {
    public enum Quality implements TranslatableEnum {
        /** Todo el detalle; solo se simplifica lo que está tan lejos que no se distingue. */
        HIGH(30_000, 1F),
        MEDIUM(12_000, 1.8F),
        LOW(6_000, 3F);

        /** Chispas que puede haber a la vez antes de simplificar los adornos. */
        public final int budget;
        /** Tamaño en píxeles por debajo del cual se agrupan chispas. */
        public final float minPixels;

        Quality(int budget, float minPixels) { this.budget = budget; this.minPixels = minPixels; }

        @Override
        public Component getTranslatedName() { return Component.translatable("crafters_fireworks.quality." + name().toLowerCase(Locale.ROOT)); }
    }

    public enum BoxAccess implements TranslatableEnum {
        /** Quien colocó la caja, los operadores y quien esté en creativo. */
        OWNER,
        /** Solo operadores y quien esté en creativo. */
        ADMINS;

        @Override
        public Component getTranslatedName() { return Component.translatable("crafters_fireworks.access." + name().toLowerCase(Locale.ROOT)); }
    }

    public static final ModConfigSpec.EnumValue<Quality> QUALITY;
    public static final ModConfigSpec.EnumValue<BoxAccess> BOX_ACCESS;
    public static final ModConfigSpec.IntValue MAX_SHOWS, VIEW_DISTANCE;
    public static final ModConfigSpec.BooleanValue ALLOW_LOOP;
    static final ModConfigSpec CLIENT, SERVER;

    static {
        ModConfigSpec.Builder c = new ModConfigSpec.Builder();
        QUALITY = c.comment("Calidad de los fuegos artificiales: HIGH, MEDIUM o LOW").defineEnum("quality", Quality.HIGH);
        CLIENT = c.build();

        ModConfigSpec.Builder s = new ModConfigSpec.Builder();
        BOX_ACCESS = s.comment("Quien puede editar y comenzar las cajas: OWNER (quien la coloco y administradores) o ADMINS (solo administradores)").defineEnum("box_access", BoxAccess.OWNER);
        MAX_SHOWS = s.comment("Espectaculos que pueden estar en marcha a la vez en todo el servidor").defineInRange("max_shows", 8, 0, 200);
        ALLOW_LOOP = s.comment("Permitir que las cajas repitan su espectaculo sin parar").define("allow_loop", true);
        VIEW_DISTANCE = s.comment("Distancia en bloques a la que los jugadores ven las explosiones").defineInRange("view_distance", 320, 64, 512);
        SERVER = s.build();
    }

    private Config() { }
}
