package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Las formas propias del mod que no existen en Minecraft: sauce, palmera, crossette, trueno y abejas. */
final class SpecialStar {
    private static final float DRAG = .91f, SPLIT = 14;

    /** v = dirección; u = hacia dónde se aparta al partirse (solo crossette); lead = la que se ve antes de partirse. */
    private record P(float vx, float vy, float vz, float ux, float uy, float uz, boolean lead, int color, int fade, float life, float seed) { }

    final float life, reach;
    /** Cuánto cuesta dibujarla, contando estelas. */
    final int weight;
    private final int shape;
    private final boolean trail, twinkle;
    private final float scale;
    private final List<P> points = new ArrayList<>();
    private float x, y, z, drop;

    SpecialStar(Shell.Star s, float scale, Random r) {
        shape = s.shape();
        trail = s.trail();
        twinkle = s.twinkle();
        this.scale = scale;
        switch (shape) {
            case Shell.WILLOW -> {
                for (int i = 0; i < 130; i++) {
                    float[] d = sphere(i, 130, r);
                    float v = .44f * (.82f + r.nextFloat() * .3f);
                    add(s, r, d[0] * v, (d[1] * .8f + .2f) * v, d[2] * v, null, true, 92 + r.nextInt(26));
                }
                life = 118; reach = 7.5f; weight = 130 * 11;
            }
            case Shell.PALM -> {
                // Pocas ramas gruesas que suben y se doblan como hojas
                int arms = 9;
                for (int a = 0; a < arms; a++) {
                    double turn = a * Math.PI * 2 / arms + r.nextFloat() * .3, up = .4 + (a % 3) * .28 + r.nextFloat() * .15;
                    for (int k = 0; k < 4; k++) {
                        float v = .62f * (1 - k * .05f) * (.94f + r.nextFloat() * .1f);
                        add(s, r, (float) (Math.cos(turn) * Math.cos(up)) * v, (float) Math.sin(up) * v, (float) (Math.sin(turn) * Math.cos(up)) * v, null, true, 58 + r.nextInt(12));
                    }
                }
                life = 70; reach = 7.5f; weight = arms * 4 * 18;
            }
            case Shell.CROSSETTE -> {
                for (int i = 0; i < 26; i++) {
                    float[] d = sphere(i, 26, r);
                    // Dos direcciones perpendiculares para formar la cruz
                    float[] h = Math.abs(d[1]) > .9f ? new float[]{1, 0, 0} : new float[]{0, 1, 0};
                    float[] a = norm(cross(d, h)), b = cross(d, a);
                    double turn = r.nextFloat() * Math.PI;
                    int color = Shell.DYES[s.colors().get(i % s.colors().size())];
                    for (int k = 0; k < 4; k++) {
                        float c = (float) Math.cos(turn + k * Math.PI / 2), n = (float) Math.sin(turn + k * Math.PI / 2);
                        float[] u = {a[0] * c + b[0] * n, a[1] * c + b[1] * n, a[2] * c + b[2] * n};
                        points.add(new P(d[0] * .5f, d[1] * .5f, d[2] * .5f, u[0], u[1], u[2], k == 0, color, fade(s, r), 40 + r.nextInt(8), r.nextFloat()));
                    }
                }
                life = 48; reach = 6.5f; weight = 104 * 5;
            }
            case Shell.BEES -> {
                for (int i = 0; i < 54; i++) {
                    float[] d = sphere(i, 54, r);
                    float v = .3f + r.nextFloat() * .12f;
                    add(s, r, d[0] * v, d[1] * v, d[2] * v, null, true, 52 + r.nextInt(26));
                }
                life = 78; reach = 6.5f; weight = 54 * 8;
            }
            default -> {
                for (int i = 0; i < 150; i++) {
                    float[] d = sphere(i, 150, r);
                    float v = .25f + r.nextFloat() * .55f;
                    add(s, r, d[0] * v, d[1] * v, d[2] * v, null, true, 12 + r.nextInt(16));
                }
                life = 28; reach = 7; weight = 150;
            }
        }
    }

    private void add(Shell.Star s, Random r, float vx, float vy, float vz, float[] u, boolean lead, float life) {
        points.add(new P(vx, vy, vz, 0, 0, 0, lead, Shell.DYES[s.colors().get(r.nextInt(s.colors().size()))], fade(s, r), life, r.nextFloat()));
    }

    private static int fade(Shell.Star s, Random r) { return s.fades().isEmpty() ? -1 : Shell.DYES[s.fades().get(r.nextInt(s.fades().size()))]; }

    private static float[] sphere(int i, int n, Random r) {
        double y = 1 - 2 * (i + .5) / n, q = Math.sqrt(1 - y * y), t = i * 2.399963 + r.nextFloat() * .2;
        return new float[]{(float) (Math.cos(t) * q), (float) y, (float) (Math.sin(t) * q)};
    }

    private static float[] cross(float[] a, float[] b) { return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }

    private static float[] norm(float[] a) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return new float[]{a[0] / l, a[1] / l, a[2] / l};
    }

    private static float reached(float t) { return (1 - (float) Math.pow(DRAG, t)) / (1 - DRAG); }

    void render(float age, Anim.Sink sink, int every, float grow, int trails) {
        if (age > life) return;
        if (shape == Shell.THUNDER) {
            // Un fogonazo blanco que llena el cielo
            if (age < 5) {
                float k = 1 - age / 5;
                sink.spark(0, 0, 0, 0, -scale * 26 * (1.1f - k * .3f), 0xFFFFFF, k * .9f, 0);
                sink.spark(0, 0, 0, 0, -scale * 9, 0xFFFFFF, k, 1);
            }
        } else if (shape == Shell.PALM && age < 22) {
            // El tronco: la estela con la que llegó el cohete
            for (int i = 0; i < 16; i++)
                sink.spark((float) Math.sin(i * 1.7f) * .08f * scale, -i * .5f * scale, 0, .01f * age * age * scale * .4f, .42f * size(), 0xFFC46A, (1 - age / 22) * (1 - i / 16f), .3f);
        }
        int tail = switch (shape) {
            case Shell.WILLOW -> trails == 0 ? 3 : trails == 1 ? 6 : 11;
            case Shell.PALM -> trails == 0 ? 4 : trails == 1 ? 9 : 18;
            case Shell.BEES -> trail ? 2 + trails * 4 : 1 + trails * 2;
            case Shell.CROSSETTE -> trail ? trails * 3 : trails;
            default -> 0;
        };
        float gap = shape == Shell.WILLOW ? 22f / tail : shape == Shell.BEES ? .6f : .9f;
        float big = shape == Shell.PALM ? 1.7f : shape == Shell.CROSSETTE || shape == Shell.BEES ? 1.3f : 1;
        for (int i = 0; i < points.size(); i += every) {
            P p = points.get(i);
            if (age > p.life || shape == Shell.CROSSETTE && age < SPLIT && !p.lead) continue;
            float half = p.life * .5f, dim = age > half ? 1 - (age - half) / (p.life - half) : 1;
            int c = p.fade >= 0 && age > half ? Burst.mix(p.color, p.fade, (age - half) / 10) : p.color;
            if (shape == Shell.THUNDER) {
                dim *= hash((int) (age * 1.2f) + (int) (p.seed * 9999)) > .45f ? 1.4f : .15f;
                c = Burst.mix(c, 0xFFFFFF, .6f);
            } else if (twinkle && age > half * .8f) dim *= hash((int) (age * .8f) + (int) (p.seed * 9999)) > .5f ? 1.35f : .2f;
            c = Burst.mix(c, 0xFFFFFF, .05f + Math.max(0, .5f - age * .05f));
            for (int k = 0; k <= tail; k++) {
                // Las ramas de la palmera se ven enteras, desde el centro hasta la punta
                float old = shape == Shell.PALM ? Math.min(age, 40) * k / (tail + 1f) : k * gap, t = age - old;
                if (t < 0) break;
                place(p, t);
                float b = k == 0 ? dim : dim * .6f * (1 - k / (tail + 1f));
                sink.spark(x, y, z, drop + .012f * old, size() * big * grow * (.30f + p.seed * .14f) * (1 - k * .5f / (tail + 1)), c, b, k == 0 ? .35f : 0);
            }
        }
    }

    private float size() { return .45f + scale * .55f; }

    private void place(P p, float t) {
        float weight = shape == Shell.WILLOW ? 2.1f : shape == Shell.PALM ? 2.8f : 1, d = reached(t);
        if (shape == Shell.CROSSETTE && t > SPLIT) {
            float at = reached(SPLIT), go = at + (d - at) * .35f, side = reached(t - SPLIT) * .2f;
            x = (p.vx * go + p.ux * side) * scale;
            y = (p.vy * go + p.uy * side) * scale;
            z = (p.vz * go + p.uz * side) * scale;
        } else if (shape == Shell.BEES) {
            // Cada una da vueltas a su propio ritmo mientras se aleja, sin rumbo fijo
            float s = p.seed * 97, fast = .42f + p.seed * .3f, wide = Math.min(1, t / 9) * (.55f + p.seed * .4f), slow = Math.min(1, t / 20) * 1.5f;
            x = (p.vx * d + (float) Math.sin(t * fast + s) * wide + (float) Math.sin(t * .11f + s * 3) * slow) * scale;
            y = (p.vy * d + (float) Math.cos(t * fast + s) * wide + (float) Math.sin(t * .13f + s * 5) * slow) * scale;
            z = (p.vz * d + (float) Math.sin(t * fast * .8f + s * 2) * wide + (float) Math.cos(t * .1f + s * 7) * slow) * scale;
        } else {
            x = p.vx * d * scale;
            y = p.vy * d * scale;
            z = p.vz * d * scale;
        }
        drop = .004f * weight * (t - d) / (1 - DRAG) * (.5f + scale * .5f);
    }

    private static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65536f;
    }
}
