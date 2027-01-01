package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Design;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Texto o dibujo hecho con nubes de humo, para que se lea de día.
 * El cohete suelta una nube y de ella se abre la figura; o sube desde el suelo, sin cohete. Al final se lo lleva la brisa.
 */
final class SmokeSign extends Anim {
    /** Ticks que tarda en deshacerse, y los que tarda cada nube en tomar cuerpo. */
    private static final float GONE = 110, LATE = 30, THICKEN = 34, WISP = 75;

    /** Nube de la figura: sale de (fromX, fromY) en el momento birth y tarda trip ticks en llegar a su lugar. */
    private record P(float x, float y, float z, float fromX, float fromY, float birth, float trip, int rgb, float hue, float seed, float size) { }

    private final List<P> puffs = new ArrayList<>();
    private final int wisps;
    /** El humo viene del suelo en columnas. */
    private final boolean rising;
    /** Radio de la nube que suelta el cohete, y cuándo termina de repartirse. */
    private final float cloud, spent;
    private static final int CORE = 34;
    private final float end;

    SmokeSign(Design d, long seed) {
        Burst figure = Burst.coarse(d, seed);
        Random r = new Random(seed);
        width = figure.width;
        height = figure.height;
        margin = figure.margin * .6f;
        grain = figure.grain;
        rising = d.reveal() == Design.RISE;
        if (rising) below = d.height();
        cloud = 1.5f + Math.min(5, (width + height) * .05f);
        List<Burst.Dot> dots = figure.dots();
        // El contorno va primero para que quede detrás de las letras
        for (Burst.Dot p : dots) if (p.edge()) add(d, r, p);
        for (Burst.Dot p : dots) if (!p.edge()) add(d, r, p);
        float last = 0;
        for (P p : puffs) last = Math.max(last, p.birth + p.trip * .9f);
        settled = last;
        spent = rising ? 0 : last * .62f;
        end = settled + d.hold() * 20f;
        life = end + GONE + LATE;
        wisps = Math.min(110, puffs.size() / 3);
        weight = (puffs.size() + wisps + CORE) * 2;
        smoky = true;
    }

    private void add(Design d, Random r, Burst.Dot p) {
        float fx, fy, birth, trip;
        if (rising) {
            // Columnas cada pocos bloques, como si hubiera botes en el suelo; lo de arriba de la figura sale primero
            float up = height <= 0 ? 0 : p.y() / height + .5f;
            fx = Math.round(p.x() / 5) * 5 + (r.nextFloat() - .5f) * 1.2f;
            fy = .5f - below;
            birth = (1 - up) * 34 + r.nextFloat() * 40;
            trip = 70 + below * .8f;
        } else {
            double turn = r.nextFloat() * Math.PI * 2;
            float away = cloud * (float) Math.sqrt(r.nextFloat());
            fx = (float) Math.cos(turn) * away;
            fy = (float) Math.sin(turn) * away;
            birth = switch (d.reveal()) {
                case Design.LETTERS -> p.delay() * 2.6f + r.nextFloat() * 12;
                case Design.WRITE -> p.delay() * 2.8f + r.nextFloat() * 6;
                default -> r.nextFloat() * 22;
            };
            trip = 46 + Math.min(34, (float) Math.hypot(p.x(), p.y()) * .8f);
        }
        puffs.add(new P(p.x(), p.y(), p.edge() ? grain * 1.3f : 0, fx, fy, birth, trip, p.rgb(), p.hue(), p.seed(), grain * (1.6f + r.nextFloat() * .65f)));
    }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) { }

    @Override
    public void smoke(float age, Puff sink, int skip) {
        for (int i = 0; i < puffs.size(); i += skip) {
            P p = puffs.get(i);
            float t = age - p.birth, q = Math.max(0, age - end - p.seed * LATE) / GONE;
            if (t < 0 || q >= 1) continue;
            float go = smooth(t / p.trip), thick = smooth(t / THICKEN), loose = 1 - go;
            // Desde el suelo sube derecho y solo arriba se reparte
            float side = rising ? smooth((t / p.trip - .45f) / .55f) : go;
            float x = p.fromX + (p.x - p.fromX) * side, y = p.fromY + (p.y - p.fromY) * go;
            // Se enrosca mientras llega y respira un poco cuando ya se lee
            float curl = grain * (.1f + loose * 1.1f);
            x += (float) Math.sin(age * .06f + p.seed * 6.28f + p.y * .2f) * curl;
            y += (float) Math.cos(age * .05f + p.seed * 9) * curl * .7f;
            // Llega como neblina ancha y tenue, y se va condensando
            float size = p.size * (1 + loose * 1.1f) * (.6f + .4f * thick) * (1 + .07f * (float) Math.sin(age * .07f + p.seed * 20)), alpha = thick * (.95f - loose * .68f);
            if (q > 0) {
                x += q * q * (4 + height * .3f) + p.x * q * .12f;
                y += q * (p.seed * .6f + .2f) * (1.5f + height * .14f);
                size *= 1 + q * 1.4f;
                alpha *= (1 - q) * (1 - q);
            }
            sink.puff(x, y, p.z, size * (skip > 1 ? 1.35f : 1), color(p, age), alpha, (int) (p.seed * 3.99f));
        }
        // La nube que suelta el cohete: se queda mientras de ella va saliendo la figura
        for (int i = 0; i < CORE && age < spent; i += skip) {
            float a = hash(i) * 6.2832f, far = cloud * (.25f + .85f * hash(i + 99)) * (1 - (float) Math.exp(-age / 6)), left = 1 - age / spent;
            P p = puffs.get((int) (hash(i + 7) * puffs.size()));
            sink.puff((float) Math.cos(a) * far * 1.25f, (float) Math.sin(a) * far, (hash(i + 31) - .5f) * cloud, (cloud * .55f + .6f) * (.5f + .5f * Math.min(1, age / 10)),
                    color(p, age), Math.min(1, .4f + age / 5) * .9f * Math.min(1, left * 1.8f), i % 4);
        }
        // Jirones que se desprenden y suben, para que no parezca una figura pegada en el cielo
        for (int i = 0; i < wisps; i += skip) {
            float t = age - i * WISP / wisps;
            if (t < 0) continue;
            int lap = (int) (t / WISP);
            float q = t / WISP - lap, seed = hash(i * 131 + lap * 7919), born = age - q * WISP;
            P p = puffs.get((int) (seed * puffs.size()));
            if (born < p.birth + p.trip * .7f || born > end) continue;
            sink.puff(p.x + q * q * (1 + height * .1f) + (float) Math.sin(q * 5 + seed * 9) * grain * .6f, p.y + q * (1.2f + height * .13f), -grain * .5f,
                    grain * (1.1f + q * 1.5f), color(p, age), .42f * (float) Math.sin(Math.PI * q), i % 4);
        }
    }

    private static int color(P p, float age) { return p.hue < 0 ? p.rgb : Burst.hsv(p.hue * .9f - age * .004f, .75f, 1); }

    private static float smooth(float u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    private static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65536f;
    }
}
