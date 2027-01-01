package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Ground;
import java.util.Random;

/** Cañón de confeti: papelitos que salen de golpe y bajan girando, con serpentinas si se quiere. El origen está en el suelo. */
final class Confetti extends Anim {
    private static final int[] PARTY = {0xFF3B3B, 0xFF8A2B, 0xFFD54A, 0x3DDC5A, 0x2EC8E6, 0x4A6BFF, 0xB05BFF, 0xFF4FD8, 0xFFFFFF};
    private static final float REST = 50;
    private static final int LINKS = 14;

    /** top = altura que alcanza; fall = velocidad al caer; down = cuándo toca el piso. */
    private record P(float birth, float x, float z, float top, float fall, float down, int color, float size, float seed) { }

    private final P[] papers, ribbons;
    // Resultado de move()
    private float px, py, pz, alpha;

    Confetti(Ground f) {
        Random r = new Random(11);
        float h = f.height(), w = f.width(), run = Math.max(0, f.seconds() - 2) * 20f;
        int n = (int) Math.min(620, 220 + f.seconds() * 30);
        papers = new P[n];
        // Casi la mitad sale en el primer golpe y el resto sigue soplando
        for (int i = 0; i < n; i++) papers[i] = piece(f, r, run > 0 && i > n * .45f ? r.nextFloat() * run : r.nextFloat() * 2, h, w, .3f + r.nextFloat() * .18f);
        ribbons = new P[f.crackle() ? 14 : 0];
        for (int i = 0; i < ribbons.length; i++) ribbons[i] = piece(f, r, r.nextFloat() * 2 + (i % 2) * run * r.nextFloat(), h, w * .9f, .2f);
        for (P p : papers) life = Math.max(life, p.birth + p.down + REST);
        for (P p : ribbons) life = Math.max(life, p.birth + p.down + REST);
        width = w * 1.2f;
        height = h * 1.08f;
        settled = 16;
        grain = .32f;
        weight = n + ribbons.length * LINKS;
        smoky = true;
    }

    private static P piece(Ground f, Random r, float birth, float h, float w, float size) {
        double a = r.nextFloat() * Math.PI * 2;
        float out = w * .55f * (float) Math.sqrt(r.nextFloat()), top = h * (.45f + r.nextFloat() * .55f), fall = (.055f + h * .0035f) * (.75f + r.nextFloat() * .5f);
        int color = f.pixel() ? PARTY[r.nextInt(PARTY.length)] : r.nextInt(6) == 0 ? 0xFFFFFF : r.nextBoolean() ? f.color() : f.color2();
        return new P(birth, (float) Math.cos(a) * out, (float) Math.sin(a) * out, top, fall, top / fall + 24, color, size, r.nextFloat());
    }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) {
        // Soplido del cañón
        if (age < 4) sink.spark(0, .6f, 0, 0, -3 * (1 - age / 5), 0xFFF3D0, (1 - age / 4) * .6f, 0);
    }

    @Override
    public void paper(float age, Paper sink, int skip) {
        for (int i = 0; i < papers.length; i += skip) {
            P p = papers[i];
            float t = age - p.birth;
            if (!move(p, t)) continue;
            // En el piso queda acostado y quieto
            float air = Math.min(t, p.down);
            sink.paper(px, py, pz, p.size * (skip > 1 ? 1.35f : 1), p.color, alpha, p.seed * 50 + air * (.05f + p.seed * .1f), Math.abs((float) Math.cos(air * (.2f + p.seed * .25f) + p.seed * 9)));
        }
        for (P p : ribbons) {
            float t = age - p.birth;
            if (!move(p, t)) continue;
            float open = Math.min(1, t / 14), turn = Math.min(t, p.down) * .14f + p.seed * 6;
            for (int k = 0; k < LINKS; k += skip) {
                // La serpentina se desenrolla hacia arriba en espiral y cae detrás de su punta
                float a = turn + k * .75f;
                sink.paper(px + (float) Math.cos(a) * .3f * open, Math.max(.06f, py + k * .24f * open * Math.min(1, .25f + Math.max(0, p.down - t) / 30)), pz + (float) Math.sin(a) * .3f * open,
                        .34f, p.color, alpha, .7f * (float) Math.sin(a), .35f + .65f * Math.abs((float) Math.sin(a)));
            }
        }
    }

    /** Posición en el momento t; falso si todavía no sale o ya desapareció. */
    private boolean move(P p, float t) {
        if (t < 0 || t > p.down + REST) return false;
        float air = Math.min(t, p.down), open = 1 - (float) Math.exp(-air / 5), sink = p.fall * (air - 10 * (1 - (float) Math.exp(-air / 10)));
        // Al caer se mece de lado a lado
        float swing = Math.min(1, air / 25) * .5f;
        px = p.x * open + (float) Math.sin(air * .09f + p.seed * 30) * swing + .006f * air;
        pz = p.z * open + (float) Math.cos(air * .07f + p.seed * 50) * swing;
        py = Math.max(.06f, .8f + p.top * open - sink);
        alpha = Math.min(1, (p.down + REST - t) / 20);
        return true;
    }
}
