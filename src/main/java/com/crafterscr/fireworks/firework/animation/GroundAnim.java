package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Ground;
import java.util.Random;

/**
 * Fuentes, bengalas, cascadas, molinetes, candelas, minas, baterías y humo. El origen está en el suelo.
 * Cada chispa se calcula con una fórmula a partir del tiempo, así que no hay que guardar ni mover miles de partículas.
 */
public final class GroundAnim extends Anim {
    private static final float SHOT = 9, CLIMB = 17, POP = 20;
    private static final int POP_SPARKS = 34;

    private final Ground f;
    /** Ticks que tarda la chispa en subir y, en la cascada, en recorrer la línea. Después arde todo. */
    private final float fuse, line;
    private final float h, w, run, size, span;
    private final int count;
    private final float shotEvery;
    private final SmokePuffs puffs;
    // Resultado de place(): posición y brillo de la chispa que se está dibujando
    private float px, py, pz, light;

    public GroundAnim(Ground f) {
        this.f = f;
        h = f.height();
        w = f.width();
        boolean high = f.type() == Ground.CASCADE || f.type() == Ground.WHEEL;
        fuse = high ? 10 + h * .9f : 0;
        line = f.type() == Ground.CASCADE ? 8 + w * .55f : 0;
        run = f.lasts() ? fuse + line + f.seconds() * 20f : 1;
        boolean shots = f.type() == Ground.CANDLE || f.type() == Ground.BATTERY;
        shotEvery = f.type() == Ground.BATTERY ? 4.5f : SHOT;
        puffs = f.type() == Ground.SMOKE ? new SmokePuffs(f, new Random(7)) : null;
        smoky = puffs != null;
        pixel = f.pixel();
        size = (.22f + h * .012f) * (f.type() == Ground.WHEEL ? 1.35f : 1);
        span = switch (f.type()) {
            case Ground.FLARE -> 9;
            case Ground.CASCADE -> (float) Math.sqrt(2 * h / .026f);
            case Ground.WHEEL -> 17;
            case Ground.MINE -> 1.9f * climb() * .8f;
            case Ground.SMOKE -> 128;
            default -> 2.05f * climb();
        };
        count = switch (f.type()) {
            case Ground.FLARE -> 90;
            case Ground.CASCADE -> (int) Math.min(720, w * 20 + 60);
            case Ground.WHEEL -> 420;
            case Ground.CANDLE, Ground.BATTERY, Ground.SMOKE -> 0;
            case Ground.MINE -> (int) (220 + Math.min(260, h * 12));
            default -> (int) (240 + Math.min(180, h * 8));
        };
        width = switch (f.type()) {
            case Ground.WHEEL -> w * 1.7f;
            case Ground.CANDLE, Ground.BATTERY -> w + h * .4f;
            case Ground.SMOKE -> w * 1.3f + 4;
            case Ground.CASCADE -> w + 1;
            case Ground.FLARE -> h * .9f;
            default -> w * 1.25f;
        };
        height = f.type() == Ground.WHEEL ? h + w * .8f : shots ? h * 1.15f : puffs != null ? h * 1.15f + 1 : f.type() == Ground.FLARE ? h * .6f : h * 1.05f;
        settled = f.type() == Ground.MINE ? 12 : puffs != null ? 70 : shots ? SHOT * 3 + 4 : fuse + line + Math.min(f.seconds() * 12, span + 14 + (f.type() == Ground.WHEEL ? 26 : 0));
        life = run + (shots ? CLIMB + POP : span) + 2;
        grain = size;
        weight = f.type() == Ground.BATTERY ? 900 : shots ? 420 : puffs != null ? puffs.count() : count * 3;
        if (shots) for (float t = 1; t < run; t += shotEvery) pops.add(t + CLIMB);
    }

    private float climb() { return 9 + h * 1.15f; }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) {
        int every = Math.max(skip, skipExtra);
        float grow = Burst.GROWTH[every];
        if (puffs != null) return;
        if (f.type() == Ground.CANDLE || f.type() == Ground.BATTERY) shots(age, sink, every, grow, trail);
        else if (f.type() == Ground.MINE) mine(age, sink, every, grow, trail);
        else {
            int ghosts = f.type() == Ground.FLARE ? trail : trail * 2;
            float gap = f.type() == Ground.CASCADE ? 1.1f : .7f;
            for (int i = 0; i < count; i += every) {
                float local = age - fuse - i * span / count;
                if (local < 0) continue;
                int lap = (int) (local / span);
                local -= lap * span;
                float birth = age - local;
                if (birth > run) continue;
                int id = i * 7919 + lap * 104729;
                if (f.type() == Ground.CASCADE && birth < lit((hash(id) - .5f) * w)) continue;
                int c = Burst.mix(f.color(), f.color2(), hash(id + 5));
                for (int g = 0; g <= ghosts; g++) {
                    float t = local - g * gap;
                    if (t < 0) break;
                    place(id, birth, t);
                    float b = light * (1 - g / (ghosts + 1f));
                    if (f.crackle() && t > span * .55f) b *= hash(id + (int) (age * .9f) * 31) > .5f ? 1.5f : .3f;
                    float hot = Math.max(0, 1 - t / (span * .22f));
                    sink.spark(px, py, pz, 0, size * grow * (1 - g * .09f), Burst.mix(c, 0xFFFFFF, hot * .6f), b, g == 0 ? .25f + .5f * hot : 0);
                }
            }
        }
        if (age < run + 4 && f.type() != Ground.MINE) base(age, sink);
        if (fuse > 0) ignite(age, sink, trail);
    }

    @Override
    public void smoke(float age, Puff sink, int skip) { if (puffs != null) puffs.render(age, sink, skip); }

    /** Todo sale de un golpe, en forma de abanico, y cae chisporroteando. */
    private void mine(float age, Sink sink, int every, float grow, int trail) {
        if (age < 6) {
            float k = 1 - age / 6;
            sink.spark(0, 1 + h * .05f, 0, 0, (2 + h * .2f) * 1.4f, Burst.mix(f.color(), 0xFFFFFF, .5f), k * .9f, .6f);
        }
        float up = climb() * .8f;
        for (int i = 0; i < count; i += every) {
            int id = i * 7919;
            float a = hash(id) * 6.2832f, b = hash(id + 1), c = hash(id + 2), top = h * (.3f + b * .7f), end = span * (.75f + c * .25f);
            int color = Burst.mix(f.color(), f.color2(), hash(id + 5));
            for (int g = 0; g <= trail * 2; g++) {
                float t = age - g * .7f;
                if (t < 0 || t > end) continue;
                float q = t / end, out = w * .62f * (float) Math.sqrt(hash(id + 3)) * (1 - (1 - q) * (1 - q)), slow = t / up;
                float bright = (q < .5f ? 1 : 1 - (q - .5f) * 2) * (1 - g / (trail * 2 + 1f));
                if (f.crackle() && q > .5f) bright *= hash(id + (int) (age * .9f) * 31) > .5f ? 1.6f : .25f;
                float hot = Math.max(0, 1 - t / 7);
                sink.spark((float) Math.cos(a) * out, Math.max(.05f, top * (2 * slow - slow * slow)), (float) Math.sin(a) * out, 0, size * 1.15f * grow * (1 - g * .09f),
                        Burst.mix(color, 0xFFFFFF, hot * .7f), bright, g == 0 ? .3f + .5f * hot : 0);
            }
        }
    }

    /** Momento en que la línea de la cascada se enciende en x: primero los extremos y al final el centro. */
    private float lit(float x) { return fuse + line * (1 - Math.min(1, Math.abs(x) * 2 / w)); }

    /** Chispas que suben desde el suelo y encienden la figura, dejando brasas que caen. */
    private void ignite(float age, Sink sink, int trail) {
        float end = fuse + line;
        if (age > end + 24) return;
        int embers = trail == 0 ? 10 : 30;
        for (int side = f.type() == Ground.CASCADE ? -1 : 1; side <= 1; side += 2) {
            for (int k = embers; k >= 0; k--) {
                float old = k * 24f / embers, t = age - old;
                if (t < 0 || t > end) continue;
                float x, y;
                if (t < fuse || line == 0) {
                    // Sube con un leve vaivén
                    x = f.type() == Ground.CASCADE ? side * w / 2 : 0;
                    x += (float) Math.sin(t * .7f) * .1f;
                    y = h * t / fuse;
                } else {
                    x = side * w / 2 * (1 - (t - fuse) / line);
                    y = h;
                }
                int id = (int) (t * 3) * 53 + side * 977;
                float fall = .009f * old * old, drift = (hash(id) - .5f) * .07f * old;
                float b = 1 - old / 24;
                sink.spark(x + drift, Math.max(.05f, y - fall), (hash(id + 1) - .5f) * .05f * old, 0, size * (k == 0 ? 2.6f : 1.2f * b + .3f),
                        k == 0 ? 0xFFF6E0 : Burst.mix(f.color(), 0xFFC46A, .5f), k == 0 ? 1 : b * b, k == 0 ? 1 : .3f * b);
            }
        }
    }

    /** Resplandor en la boca, que tiembla un poco. */
    private void base(float age, Sink sink) {
        float k = Math.min(1, age / 5) * Math.min(1, (run + 4 - age) / 6) * (.75f + .25f * hash((int) (age * 1.3f)));
        switch (f.type()) {
            case Ground.CASCADE -> {
                int n = Math.max(2, Math.round(w / .8f));
                for (int i = 0; i <= n; i++) if (age > lit(-w / 2 + w * i / n)) sink.spark(-w / 2 + w * i / n, h, 0, 0, .55f, f.color(), k * (.6f + .4f * hash(i * 17 + (int) (age * .8f))), .8f);
            }
            case Ground.WHEEL -> { if (age > fuse) sink.spark(0, h, 0, 0, w * .22f, f.color(), k * Math.min(1, .3f + (age - fuse) / 20), 1); }
            case Ground.FLARE -> {
                // El resplandor se levanta un poco para no cortarse contra el piso
                float glow = .8f + h * .17f;
                sink.spark(0, glow, 0, 0, glow * 2.5f, f.color(), k * .5f, 0);
                sink.spark(0, .7f, 0, 0, h * .34f, Burst.mix(f.color(), 0xFFFFFF, .5f), k, 1);
            }
            default -> sink.spark(0, .3f + h * .012f, 0, 0, .8f + h * .03f, f.color(), k * .8f, .8f);
        }
    }

    private void place(int id, float birth, float t) {
        float a = hash(id), b = hash(id + 1), c = hash(id + 2), q = t / span;
        // Al encenderse crece y al acabarse se va quedando sin fuerza
        float since = birth - (f.type() == Ground.CASCADE ? lit((a - .5f) * w) : fuse);
        float power = Math.min(1, (f.type() == Ground.WHEEL ? .2f + since / 45 : .45f + since / 26)) * Math.min(1, .35f + (run - birth) / 24);
        switch (f.type()) {
            case Ground.FLARE -> {
                float ang = a * 6.2832f, el = b * 2 - 1, r = (1 - (float) Math.pow(.75, t)) * h * .42f * (.5f + c * .5f) * power, flat = (float) Math.sqrt(1 - el * el);
                px = (float) Math.cos(ang) * flat * r;
                pz = (float) Math.sin(ang) * flat * r;
                py = .7f + Math.abs(el) * r - .004f * t * t;
                light = 1 - q;
            }
            case Ground.CASCADE -> {
                px = (a - .5f) * w + (b - .5f) * .05f * t;
                pz = (c - .5f) * .03f * t;
                py = h - .013f * t * t * (.88f + b * .12f);
                light = (q < .8f ? 1 : (1 - q) * 5) * (.55f + c * .45f) * Math.min(1, power + .2f);
            }
            case Ground.WHEEL -> {
                // Seis brazos; las chispas salen hacia atrás, como si empujaran la rueda
                int arm = (int) (a * 6);
                // Arranca despacio y toma velocidad; el ángulo crece siempre, sin saltos
                float turn = since < 50 ? .04f * since + .0028f * since * since : 9 + .32f * (since - 50), ang = turn + arm * 1.0472f, r = w * .3f;
                float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang), v = w * .034f * (.7f + b * .6f) * (.3f + .7f * power), go = (1 - (float) Math.pow(.93, t)) / .07f;
                px = ca * r + (sa * .9f + ca * .35f) * v * go;
                py = h + sa * r + (-ca * .9f + sa * .35f) * v * go - .006f * t * t;
                pz = (c - .5f) * .03f * t;
                light = (1 - q) * 1.25f * Math.min(1, power + .2f);
            }
            default -> {
                float rise = climb(), top = h * (.62f + b * .38f) * power, g = 2 * top / (rise * rise), ang = a * 6.2832f;
                float out = w * .62f * (float) Math.sqrt(c) * t / span;
                px = (float) Math.cos(ang) * out;
                pz = (float) Math.sin(ang) * out;
                py = Math.max(0, .15f + 2 * top / rise * t - .5f * g * t * t);
                light = (q < .5f ? 1 : 1 - (q - .5f) * 1.9f) * (.7f + .3f * c);
            }
        }
    }

    /** Bolas que salen una tras otra y se abren arriba. La batería las dispara más rápido, barriendo en abanico. */
    private void shots(float age, Sink sink, int every, float grow, int trail) {
        int shot = 0;
        for (float birth = 1; birth < run; birth += shotEvery, shot++) {
            float t = age - birth;
            if (t < 0) break;
            if (t > CLIMB + POP) continue;
            int id = shot * 7919;
            int c = shot % 2 == 0 ? f.color() : f.color2();
            boolean fan = f.type() == Ground.BATTERY;
            // El abanico va y vuelve en 8 pasos
            float sweep = Math.abs((shot % 16) - 8) / 4f - 1;
            float tx = fan ? sweep * w / 2 : (hash(id) - .5f) * w, tz = (hash(id + 1) - .5f) * (fan ? .6f : w * .4f), ty = fan ? h * (1 - .22f * sweep * sweep) : h * (.86f + hash(id + 2) * .14f);
            if (t < CLIMB) {
                int n = 2 + trail * 4;
                for (int g = 0; g < n; g++) {
                    float u = (t - g * .55f) / CLIMB;
                    if (u < 0) break;
                    float e = 1 - (1 - u) * (1 - u);
                    sink.spark(tx * u, ty * e + .2f, tz * u, 0, size * 1.9f * (1 - g * .07f), g == 0 ? Burst.mix(c, 0xFFFFFF, .4f) : c, 1 - g / (float) n, g == 0 ? 1 : 0);
                }
            } else {
                float p = t - CLIMB, r = (1 - (float) Math.pow(.84, p)) * (1 + h * (fan ? .15f : .13f)), fade = 1 - p / POP;
                if (p < 3) sink.spark(tx, ty + .2f, tz, 0, h * .22f, Burst.mix(c, 0xFFFFFF, .5f), (1 - p / 3) * .7f, 0);
                for (int i = 0; i < POP_SPARKS; i += every) {
                    float y = 1 - 2 * (i + .5f) / POP_SPARKS, q = (float) Math.sqrt(1 - y * y), ang = i * 2.39996f + shot;
                    float b = f.crackle() && p > 8 ? fade * (hash(id + i + (int) (age * .9f) * 31) > .5f ? 1.5f : .3f) : fade;
                    sink.spark(tx + (float) Math.cos(ang) * q * r, ty + .2f + y * r - .005f * p * p, tz + (float) Math.sin(ang) * q * r, 0, size * (fan ? 1.6f : 1.25f) * grow, c, b, .25f);
                }
            }
        }
    }

    private static float hash(int i) {
        int h = i * 374761393;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65536f;
    }
}
