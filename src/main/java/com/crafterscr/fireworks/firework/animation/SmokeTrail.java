package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Art;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Estela de color que deja un cohete de humo al subir. El origen es el punto de lanzamiento. */
public final class SmokeTrail extends Anim {
    private static final float LINGER = 62;
    private static final int PER_TICK = 3;

    private final float rise, top, forward, side;
    private final int[] colors;

    /** forward y side = cuánto avanza y se desvía mientras sube, igual que el cohete. */
    public SmokeTrail(Firework f, float forward, float side) {
        rise = f.rise();
        top = f.height();
        this.forward = forward;
        this.side = side;
        colors = colors(f);
        width = Math.abs(side) * 2 + Math.abs(forward) * 2 + 4;
        height = top * 2;
        life = rise + LINGER;
        grain = .8f;
        weight = (int) (LINGER * PER_TICK);
        smoky = true;
    }

    /** Colores del humo de un fuego artificial. */
    public static int[] colors(Firework f) {
        List<Integer> out = new ArrayList<>();
        if (f instanceof Shell s) for (Shell.Star st : s.stars()) for (int c : st.colors()) out.add(Shell.DYES[c]);
        if (f instanceof Design d) {
            if (d.mode() == Design.RAINBOW && !d.title().isBlank()) return new int[]{0xFF5A5A, 0xFFD54A, 0x3DDC5A, 0x4AA3FF, 0xFF4FD8};
            if (!d.title().isBlank()) {
                out.add(d.colors().get(0));
                if (d.mode() != Design.SOLID) out.add(d.color2());
            }
            // Del dibujo se toman algunas celdas repartidas
            Random r = new Random(5);
            Art a = d.art();
            for (int i = 0; i < 300 && !a.isEmpty() && out.size() < 6; i++) {
                int c = a.at(r.nextInt(a.n()), r.nextInt(a.n()));
                if (c != 0) out.add(Art.PALETTE[c]);
            }
            if (out.isEmpty()) out.add(a.isEmpty() ? 0xFFFFFF : a.mainColor());
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) { }

    @Override
    public void smoke(float age, Puff sink, int skip) {
        int last = (int) (Math.min(age, rise) * PER_TICK);
        for (int i = Math.max(0, (int) ((age - LINGER) * PER_TICK)); i <= last; i += skip) {
            float birth = i / (float) PER_TICK, old = age - birth, u = birth / rise, q = old / LINGER;
            if (old < 0 || q >= 1) continue;
            float a = hash(i) * 6.2832f, out = (.15f + old * .016f) * (.4f + hash(i + 7));
            sink.puff(side * u + (float) Math.cos(a) * out, top * (1 - (float) Math.pow(1 - u, 1.7)) + old * .012f, forward * u + (float) Math.sin(a) * out,
                    (.45f + 1.15f * (1 - (float) Math.exp(-old / 14))) * (skip > 1 ? 1.3f : 1), colors[i / 2 % colors.length], .9f * (1 - q) * (1 - q * .4f), i % 4);
        }
    }

    private static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65536f;
    }
}
