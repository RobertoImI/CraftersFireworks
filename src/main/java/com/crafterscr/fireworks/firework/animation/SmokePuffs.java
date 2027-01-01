package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Nubes de humo de colores, pensadas para verse de día. Sirve para la bola del cielo y para el bote del suelo. */
final class SmokePuffs {
    /** birth = cuándo sale; v = hacia dónde; rise = altura a la que tiende. */
    private record P(float birth, float vx, float vy, float vz, float rise, int color, float life, float size, int look) { }

    final float life;
    private final boolean ground;
    private final float scale;
    private final List<P> puffs = new ArrayList<>();

    /** Una bola que se abre en el cielo y queda flotando. */
    SmokePuffs(Shell.Star s, float scale, Random r) {
        ground = false;
        this.scale = scale;
        int n = 84;
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + .5) / n, q = Math.sqrt(1 - y * y), t = i * 2.399963;
            float v = .55f * (float) Math.sqrt(.25 + r.nextFloat() * .75);
            puffs.add(new P(0, (float) (Math.cos(t) * q) * v, (float) y * v, (float) (Math.sin(t) * q) * v, 0,
                    Shell.DYES[s.colors().get(r.nextInt(s.colors().size()))], 110 + r.nextInt(50), 1.5f + r.nextFloat() * .7f, r.nextInt(4)));
        }
        life = 162;
    }

    /** Una columna que sale sin parar y se ensancha al subir. */
    SmokePuffs(Ground g, Random r) {
        ground = true;
        scale = 1;
        float run = g.seconds() * 20f;
        int n = Math.min(420, (int) (run * .9f));
        for (int i = 0; i < n; i++) {
            double a = r.nextFloat() * Math.PI * 2;
            float out = g.width() * .5f * (float) Math.sqrt(r.nextFloat());
            puffs.add(new P(i * run / n, (float) Math.cos(a) * out, 0, (float) Math.sin(a) * out, g.height() * (.75f + r.nextFloat() * .3f),
                    Burst.mix(g.color(), g.color2(), r.nextFloat()), 90 + r.nextInt(40), .55f + g.height() * .07f + r.nextFloat() * .4f, r.nextInt(4)));
        }
        life = run + 130;
    }

    int count() { return puffs.size(); }

    void render(float age, Anim.Puff sink, int every) {
        for (int i = 0; i < puffs.size(); i += every) {
            P p = puffs.get(i);
            float t = age - p.birth;
            if (t < 0 || t > p.life) continue;
            float q = t / p.life, open = 1 - (float) Math.exp(-t / (ground ? 34 : 7));
            float x, y, z;
            if (ground) {
                x = p.vx * open;
                y = .4f + p.rise * open;
                z = p.vz * open;
            } else {
                x = p.vx * open * 7 * scale;
                y = p.vy * open * 7 * scale + .006f * t * scale;
                z = p.vz * open * 7 * scale;
            }
            // Una brisa suave mueve todo hacia el mismo lado
            x += .00022f * t * t * (ground ? 1.4f : scale);
            float size = p.size * scale * (.35f + .65f * (1 - (float) Math.exp(-t / 16))) * (1 + q * .5f);
            float alpha = .9f * Math.min(1, t / 3 + .3f) * (q < .4f ? 1 : 1 - (q - .4f) * 1.5f);
            sink.puff(x, y, z, size * (every > 1 ? 1.3f : 1), p.color, alpha, p.look);
        }
    }
}
