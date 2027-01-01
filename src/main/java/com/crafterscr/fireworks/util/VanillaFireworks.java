package com.crafterscr.fireworks.util;

import com.crafterscr.fireworks.firework.Shell;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/** Convierte entre los fuegos normales del diseñador y los de Minecraft. */
public final class VanillaFireworks {
    private static final FireworkExplosion.Shape[] SHAPES = {FireworkExplosion.Shape.SMALL_BALL, FireworkExplosion.Shape.LARGE_BALL,
            FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.CREEPER, FireworkExplosion.Shape.BURST};

    private VanillaFireworks() { }

    public static Fireworks toFireworks(Shell s) {
        List<FireworkExplosion> out = new ArrayList<>();
        for (Shell.Star st : s.stars())
            out.add(new FireworkExplosion(SHAPES[st.shape()], colors(st.colors()), colors(st.fades()), st.trail(), st.twinkle()));
        return new Fireworks(s.flightLevel(), out);
    }

    private static IntList colors(List<Integer> dyes) {
        IntArrayList l = new IntArrayList();
        for (int d : dyes) l.add(DyeColor.byId(d).getFireworkColor());
        return l;
    }

    public static Shell fromFireworks(Fireworks f) {
        List<Shell.Star> stars = new ArrayList<>();
        for (FireworkExplosion e : f.explosions()) {
            if (stars.size() == Shell.MAX_STARS) break;
            int shape = 0;
            for (int i = 0; i < SHAPES.length; i++) if (SHAPES[i] == e.shape()) shape = i;
            stars.add(new Shell.Star(shape, dyes(e.colors()), dyes(e.fadeColors()), e.hasTrail(), e.hasTwinkle()));
        }
        return new Shell(stars, 1, f.flightDuration() >= 3 ? 60 : f.flightDuration() == 2 ? 36 : 20);
    }

    private static List<Integer> dyes(IntList rgb) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < Math.min(64, rgb.size()); i++) out.add(Shell.nearestDye(rgb.getInt(i)));
        return out;
    }
}
