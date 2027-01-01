package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Simula las explosiones normales: sirve para la vista previa y para los tamaños mayores que el original. */
public final class ShellBurst extends Anim {
    private static List<float[]> faceLine, faceFill;

    private static final float DRAG = .91f;

    private record P(float vx, float vy, float vz, int color, int fade, float life, boolean trail, boolean twinkle, float seed) { }

    private final List<P> points = new ArrayList<>();
    private final List<SpecialStar> special = new ArrayList<>();
    private final List<SmokePuffs> puffs = new ArrayList<>();
    private final float scale;
    private final int flash;

    public ShellBurst(Shell s, long seed) {
        Random r = new Random(seed);
        scale = s.size();
        pixel = true;
        float reach = 0;
        for (Shell.Star st : s.stars()) {
            switch (st.shape()) {
                case Shell.LARGE -> { ball(st, r, .5f, 300); reach = Math.max(reach, 6); }
                case Shell.STAR -> { star(st, r); reach = Math.max(reach, 6); }
                case Shell.CREEPER -> { creeper(st, r); reach = Math.max(reach, 6); }
                case Shell.BURST -> { burst(st, r); reach = Math.max(reach, 5); }
                case Shell.SMOKE -> {
                    puffs.add(new SmokePuffs(st, scale, r));
                    smoky = true;
                    reach = Math.max(reach, 5);
                }
                case Shell.WILLOW, Shell.PALM, Shell.CROSSETTE, Shell.THUNDER, Shell.BEES -> {
                    SpecialStar x = new SpecialStar(st, scale, r);
                    special.add(x);
                    reach = Math.max(reach, x.reach);
                    thunder |= st.shape() == Shell.THUNDER;
                    buzz |= st.shape() == Shell.BEES;
                    if (st.shape() == Shell.CROSSETTE) pops.add(14f);
                }
                default -> { ball(st, r, .25f, 90); reach = Math.max(reach, 3.2f); }
            }
        }
        flash = Shell.DYES[s.stars().get(0).colors().get(0)];
        width = height = reach * 2 * scale;
        float last = points.isEmpty() ? 0 : 62;
        for (SpecialStar x : special) last = Math.max(last, x.life);
        for (SmokePuffs x : puffs) last = Math.max(last, x.life);
        life = last;
        settled = special.isEmpty() && puffs.isEmpty() ? 12 : 20;
        grain = .3f * scale;
        // Cada chispa con estela dibuja varias más detrás
        for (P p : points) weight += p.trail ? 7 : 1;
        for (SpecialStar x : special) weight += x.weight;
        for (SmokePuffs x : puffs) weight += x.count() * 2;
        if (s.stars().size() > 1) pops.add(3f);
    }

    private void add(Shell.Star s, Random r, float x, float y, float z) {
        int c = Shell.DYES[s.colors().get(r.nextInt(s.colors().size()))];
        int f = s.fades().isEmpty() ? -1 : Shell.DYES[s.fades().get(r.nextInt(s.fades().size()))];
        points.add(new P(x, y, z, c, f, 48 + r.nextInt(12), s.trail(), s.twinkle(), r.nextFloat()));
    }

    private void ball(Shell.Star s, Random r, float speed, int n) {
        for (int i = 0; i < n; i++) {
            double y = 1 - 2 * (i + .5) / n, q = Math.sqrt(1 - y * y), t = i * 2.399963 + r.nextFloat() * .2;
            double v = speed * (1 + r.nextGaussian() * .06);
            add(s, r, (float) (Math.cos(t) * q * v), (float) (y * v), (float) (Math.sin(t) * q * v));
        }
    }

    private void star(Shell.Star s, Random r) {
        for (int e = 0; e < 10; e++) {
            double a0 = e * Math.PI / 5, a1 = (e + 1) * Math.PI / 5, r0 = e % 2 == 0 ? .55 : .23, r1 = e % 2 == 0 ? .23 : .55;
            for (int k = 0; k < 9; k++) {
                double u = k / 9.0;
                add(s, r, (float) (Math.sin(a0) * r0 * (1 - u) + Math.sin(a1) * r1 * u), (float) (Math.cos(a0) * r0 * (1 - u) + Math.cos(a1) * r1 * u), 0);
            }
        }
    }

    private void creeper(Shell.Star s, Random r) {
        List<float[]> shape = scale > 1 ? faceFill : faceLine;
        if (shape == null) { ball(s, r, .5f, 220); return; }
        for (float[] p : shape) add(s, r, p[0] * .5f, p[1] * .5f, 0);
    }

    /** Recibe media figura del juego; la otra mitad es su espejo. Guarda el trazo original y la figura rellena. */
    public static void setFace(double[][] half) {
        List<float[]> line = new ArrayList<>(), fill = new ArrayList<>();
        double mx = 0, lo = 0, hi = 0;
        for (double[] p : half) { mx = Math.max(mx, p[0]); lo = Math.min(lo, p[1]); hi = Math.max(hi, p[1]); }
        for (int i = 1; i < half.length; i++)
            for (int k = 1; k <= 4; k++) {
                float x = (float) (half[i - 1][0] + (half[i][0] - half[i - 1][0]) * k / 4), y = (float) (half[i - 1][1] + (half[i][1] - half[i - 1][1]) * k / 4);
                line.add(new float[]{x, y});
                line.add(new float[]{-x, y});
            }
        double step = .2 / 3;
        for (double y = lo + step / 2; y < hi; y += step)
            for (double x = step / 2; x < mx; x += step)
                if (inside(half, x, y)) {
                    fill.add(new float[]{(float) x, (float) y});
                    fill.add(new float[]{(float) -x, (float) y});
                }
        faceLine = line;
        faceFill = fill.isEmpty() ? line : fill;
    }

    private static boolean inside(double[][] p, double x, double y) {
        boolean in = false;
        for (int i = 0, j = p.length - 1; i < p.length; j = i++)
            if (p[i][1] > y != p[j][1] > y && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) in = !in;
        return in;
    }

    private void burst(Shell.Star s, Random r) {
        float dx = (float) r.nextGaussian() * .05f, dz = (float) r.nextGaussian() * .05f;
        for (int i = 0; i < 90; i++)
            add(s, r, (float) r.nextGaussian() * .15f + dx, r.nextFloat() * .5f, (float) r.nextGaussian() * .15f + dz);
    }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) {
        if (age < 5 && !(points.isEmpty() && special.isEmpty())) sink.spark(0, 0, 0, 0, -scale * 5f, Burst.mix(flash, 0xFFFFFF, .6f), (1 - age / 5) * .8f, 0);
        int every = Math.max(skip, skipExtra);
        float grow = Burst.GROWTH[every];
        for (SpecialStar x : special) x.render(age, sink, every, grow, trail);
        for (int i = 0; i < points.size(); i += every) {
            P p = points.get(i);
            if (age > p.life) continue;
            if (p.trail && trail > 0)
                for (float b = 3.5f; b < Math.min(age, p.life / 3); b += trail == 2 ? 2 : 4) {
                    float ghost = age - b + p.life * .5f;
                    if (ghost < p.life) draw(p, b, ghost, .26f, grow, sink);
                }
            // Al abrirse hay muchas chispas juntas: se atenúan para que no se vea todo blanco
            draw(p, age, age, Math.min(1, .35f + age * .07f), grow, sink);
        }
    }

    @Override
    public void smoke(float age, Puff sink, int skip) { for (SmokePuffs x : puffs) x.render(age, sink, skip); }

    private void draw(P p, float at, float age, float mul, float grow, Sink sink) {
        if (p.twinkle && age > p.life / 3 && ((int) ((age + p.life) / 3) & 1) != 0) return;
        float d = (1 - (float) Math.pow(DRAG, at)) / (1 - DRAG);
        float drop = .004f * (at - d) / (1 - DRAG) * (.5f + scale * .5f);
        float half = p.life / 2, bright = mul * (age > half ? 1 - (age - half) / p.life * 1.6f : 1);
        if (bright <= 0) return;
        int c = p.fade >= 0 && age > half ? Burst.mix(p.color, p.fade, (age - half) / 8f) : p.color;
        // Un poco más claro que el tinte, porque las chispas brillan
        c = Burst.mix(c, 0xFFFFFF, .04f + Math.max(0, .35f - at * .06f));
        sink.spark(p.vx * d * scale, p.vy * d * scale, p.vz * d * scale, drop, (.30f + p.seed * .16f) * (.45f + scale * .55f) * grow, c, bright, mul > .3f ? .12f : 0);
    }
}
