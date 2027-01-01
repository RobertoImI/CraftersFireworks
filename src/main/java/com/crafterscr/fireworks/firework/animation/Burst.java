package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Art;
import com.crafterscr.fireworks.firework.Design;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Convierte un diseño en chispas y calcula dónde está cada una en cualquier momento.
 * La vista previa y el mundo usan esta misma clase, por eso se ven igual.
 * Distancias en bloques, tiempo en ticks.
 */
public final class Burst extends Anim {
    private static final class P {
        float ox, oy, tx, ty, tz, delay, seed, size, stagger, hue;
        int color;
        boolean art;
        int kind; // 0 texto, 1 contorno, 2 esfera, 3 anillo, 4 chispas, 5 sauce
    }

    private static final float GROW = 16, FADE = 34;
    private static final int MAX_POINTS = 4200, COARSE_POINTS = 900;
    private static final float SETTLED = 1 - (float) Math.pow(2, -9);
    /** Cuánto crece cada chispa al dibujar 1 de cada 1, 2, 3 o 4. */
    static final float[] GROWTH = {1f, 1f, 1.41f, 1.73f, 2f};

    public final Design design;
    private final float radius;
    private final List<P> points = new ArrayList<>();
    private final float textEnd;
    private float spacing;

    public Burst(Design d, long seed) { this(d, seed, false); }

    /** Un punto de la figura, para quien la dibuja de otra forma. ox, oy = de dónde sale; hue = -1 si no es arcoíris. */
    record Dot(float x, float y, float ox, float oy, int rgb, float hue, float delay, float seed, boolean edge) { }

    /** La figura con pocos puntos grandes: un dron o una nube por cada uno. */
    static Burst coarse(Design d, long seed) { return new Burst(d, seed, true); }

    List<Dot> dots() {
        List<Dot> out = new ArrayList<>();
        for (P p : points) if (p.kind <= 1)
            out.add(new Dot(p.tx, p.ty, p.ox, p.oy, p.color, design.mode() == Design.RAINBOW && p.kind == 0 && !p.art ? p.hue : -1, p.delay, p.seed, p.kind == 1));
        return out;
    }

    private Burst(Design d, long seed, boolean coarse) {
        this.design = d;
        this.pixel = d.pixel();
        Random r = new Random(seed);
        List<String> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (int i = 0; i < Design.MAX_LINES; i++)
            if (!d.lines().get(i).isBlank()) { lines.add(d.lines().get(i).strip()); colors.add(d.colors().get(i)); }
        FireworkFont font = FireworkFont.get(d.font());
        float cap = font.cap, unit = d.size() / cap;

        float[] widths = new float[lines.size()];
        float maxW = 1;
        for (int i = 0; i < widths.length; i++) { widths[i] = measure(font, lines.get(i)); maxW = Math.max(maxW, widths[i]); }
        float lineStep = cap * 1.62f, textH = lines.isEmpty() ? 0 : cap + lineStep * (lines.size() - 1);
        // El dibujo va arriba y el texto, si hay, debajo
        Art art = d.art();
        boolean hasArt = !art.isEmpty();
        int[] box = art.bounds();
        float cell = d.artSize() / (float) art.n(), artH = hasArt ? (box[3] - box[1] + 1) * cell : 0;
        float artU = artH / unit + (hasArt && textH > 0 ? cap * .75f : 0), totalH = Math.max(1, textH + artU);
        if (hasArt) maxW = Math.max(maxW, (box[2] - box[0] + 1) * cell / unit);
        margin = Math.max(lines.isEmpty() ? 0 : d.size(), artH * .3f);
        this.width = maxW * unit;
        this.height = totalH * unit;
        this.radius = (float) Math.hypot(width, height) / 2f;

        // Las letras de píxel usan su propia cuadrícula: 1, 2 o 3 chispas por lado de cada píxel
        boolean grid = font.px > 0;
        int sub = coarse || d.detail() <= 2 ? 1 : d.detail() <= 4 ? 2 : 3, most = coarse ? COARSE_POINTS : MAX_POINTS;
        float step = grid ? font.px / sub : cap / (coarse ? 6.5f + d.detail() * 1.2f : 9.5f + d.detail() * 2.5f);
        float maxDelay = 0;
        for (int attempt = 0; attempt < 6; attempt++) {
            points.clear();
            pops.clear();
            Map<FireworkFont.Glyph, Traced> known = new HashMap<>();
            maxDelay = 0;
            int letter = 0;
            for (int i = 0; i < lines.size(); i++) {
                float pen = -widths[i] / 2f, base = -totalH / 2f + artU + cap + i * lineStep;
                for (int cp : lines.get(i).codePoints().toArray()) {
                    FireworkFont.Glyph g = font.glyph(cp);
                    if (g.w > 0) {
                        float delay = switch (d.reveal()) {
                            case Design.LETTERS -> letter * Math.min(3f, 45f / totalLetters(lines));
                            default -> 0;
                        };
                        if (d.reveal() == Design.LETTERS) pops.add(delay);
                        emit(d, r, g, known, grid, step, pen, base, unit, maxW, i, colors.get(i), delay, lines.size());
                        maxDelay = Math.max(maxDelay, delay);
                        letter++;
                    }
                    pen += g.adv + cap * .04f;
                }
            }
            if (points.size() <= most) break;
            if (grid) { if (sub == 1) break; step = font.px / --sub; continue; }
            step *= Math.max(1.08f, 1.06f * (float) Math.sqrt(points.size() / (double) most));
        }
        if (d.reveal() == Design.WRITE) maxDelay = 34;
        int letters = points.size();
        this.spacing = step * unit;
        if (hasArt) {
            float s = emitArt(d, r, art, box, cell, height / 2f, coarse);
            if (lines.isEmpty()) spacing = s;
        }
        for (P p : points.subList(0, letters)) p.size = spacing * (d.pixel() ? (p.kind == 1 ? 1.3f : 1.5f) : p.kind == 1 ? 1.9f : 2.35f) * (font.px > 0 ? .82f + d.weight() * .06f : 1f);
        this.settled = maxDelay + GROW + 2;
        this.textEnd = maxDelay + GROW + d.hold() * 20f;
        if (!coarse) addExtras(d, r, maxDelay);
        this.life = textEnd + FADE + 14;
        this.grain = spacing;
        this.weight = points.size();
    }

    private static int totalLetters(List<String> l) { int n = 0; for (String s : l) n += s.length(); return Math.max(1, n); }

    private static float measure(FireworkFont f, String s) {
        float w = 0;
        for (int cp : s.codePoints().toArray()) w += f.glyph(cp).adv + f.cap * .04f;
        return Math.max(0, w - f.cap * .04f);
    }

    /** top = borde superior del dibujo. Devuelve la separación entre chispas. */
    private float emitArt(Design d, Random r, Art art, int[] box, float cell, float top, boolean coarse) {
        int filled = 0;
        for (int i = 0; i < art.cells().length(); i++) if (art.cells().charAt(i) != '0') filled++;
        int sub = coarse || d.detail() <= 2 ? 1 : d.detail() <= 4 ? 2 : 3;
        while (sub > 1 && filled * sub * sub > MAX_POINTS) sub--;
        float step = cell / sub, w = (box[2] - box[0] + 1) * cell, h = (box[3] - box[1] + 1) * cell;
        for (int y = box[1]; y <= box[3]; y++)
            for (int x = box[0]; x <= box[2]; x++) {
                int c = art.at(x, y);
                if (c == 0) continue;
                for (int b = 0; b < sub; b++)
                    for (int a = 0; a < sub; a++) {
                        P p = new P();
                        p.art = true;
                        p.color = Art.PALETTE[c];
                        p.tx = (x - box[0]) * cell + (a + .5f) * step - w / 2f;
                        p.ty = top - (y - box[1]) * cell - (b + .5f) * step;
                        p.tz = (r.nextFloat() - .5f) * .12f;
                        if (d.reveal() == Design.LETTERS) p.oy = top - h / 2f;
                        p.seed = r.nextFloat();
                        p.stagger = r.nextFloat() * 12;
                        if (d.reveal() == Design.WRITE) p.delay = (p.tx / w + .5f) * 32f + p.seed * 1.5f;
                        p.size = step * (d.pixel() ? 1.4f : 1.9f);
                        points.add(p);
                    }
            }
        return step;
    }

    private void emit(Design d, Random r, FireworkFont.Glyph g, Map<FireworkFont.Glyph, Traced> known, boolean grid, float step, float pen, float base, float unit, float maxW,
                      int line, int color, float delay, int lineCount) {
        float cap = d.size() / unit;
        // Grosor: mover el borde hacia dentro o hacia fuera
        float edge = new float[]{.055f, .028f, 0f, -.03f, -.06f}[d.weight() - 1] * cap;
        // Una letra repetida usa los mismos puntos: no hay que volver a calcularlos
        Traced traced = known.computeIfAbsent(g, k -> trace(d, k, grid, step, edge));
        List<float[]> pts = traced.pts();
        int solid = traced.solid();
        float cx = pen + g.adv / 2f, cy = base - cap * .45f;
        for (int k = 0; k < pts.size(); k++) {
            float lx = pen + pts.get(k)[0], ly = base + pts.get(k)[1];
            P p = new P();
            p.kind = k < solid ? 0 : 1;
            p.tx = lx * unit; p.ty = -ly * unit;
            p.tz = (r.nextFloat() - .5f) * .12f;
            if (d.reveal() == Design.LETTERS) { p.ox = cx * unit; p.oy = -cy * unit; }
            p.seed = r.nextFloat();
            p.stagger = r.nextFloat() * 12;
            float u = lx / maxW + .5f;
            p.delay = d.reveal() == Design.WRITE ? (line + u) / lineCount * 32f + p.seed * 1.5f : delay;
            p.hue = u + line * .17f;
            if (p.kind == 1) p.color = d.outlineColor();
            else {
                float v = 1f - Math.max(0, Math.min(1, -pts.get(k)[1] / cap));
                p.color = d.mode() == Design.GRAD_V ? mix(color, d.color2(), v) : d.mode() == Design.GRAD_H ? mix(color, d.color2(), u) : color;
            }
            points.add(p);
        }
    }

    /** Puntos de una letra; los primeros son el relleno y los demás el contorno. */
    private record Traced(List<float[]> pts, int solid) { }

    private static Traced trace(Design d, FireworkFont.Glyph g, boolean grid, float step, float edge) {
        List<float[]> pts = new ArrayList<>();
        if (d.hollow()) contour(g, step * .92f, grid ? 0 : edge, pts);
        else if (grid) cells(g, step, 0, pts);
        else fill(g, step, edge, pts);
        int solid = pts.size();
        if (d.outline() && grid) cells(g, step, 1, pts);
        else if (d.outline()) contour(g, step * .95f, edge - step * 1.75f, pts);
        return new Traced(pts, solid);
    }

    /** Una chispa en el centro de cada celda. border = 1: las celdas vacías que rodean la letra. */
    private static void cells(FireworkFont.Glyph g, float step, int border, List<float[]> out) {
        for (int j = (int) Math.floor(g.y / step); j * step < g.y + g.h; j++)
            for (int i = (int) Math.floor(g.x / step); i * step < g.x + g.w; i++) {
                float x = (i + .5f) * step, y = (j + .5f) * step;
                boolean in = g.dist(x, y) > 0;
                if (border == 0 ? in : !in && near(g, x, y, step)) out.add(new float[]{x, y});
            }
    }

    private static boolean near(FireworkFont.Glyph g, float x, float y, float s) {
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (g.dist(x + a * s, y + b * s) > 0) return true;
        return false;
    }

    private static void fill(FireworkFont.Glyph g, float step, float edge, List<float[]> out) {
        // Separar un poco del borde deja la silueta nítida
        float in = edge + step * .30f;
        int start = out.size();
        float row = step * .92f;
        int j = 0;
        for (float y = g.y + step * .25f; y < g.y + g.h; y += row, j++)
            for (float x = g.x + (j % 2) * step * .5f; x < g.x + g.w; x += step)
                if (g.dist(x, y) >= in) {
                    float[] p = {x, y};
                    // Los puntos cercanos al borde se acomodan sobre él
                    if (g.dist(x, y) < in + step * .62f) snap(g, p, in);
                    addSpaced(out, start, p, step * .74f);
                }
        // Completar trazos finos que la rejilla no alcanzó
        List<float[]> c = new ArrayList<>();
        contour(g, step * .9f, in, c);
        for (float[] p : c) addSpaced(out, start, p, step * .80f);
    }

    private static void contour(FireworkFont.Glyph g, float step, float level, List<float[]> out) {
        int start = out.size();
        float s = step * .33f;
        for (float y = g.y; y < g.y + g.h; y += s)
            for (float x = g.x; x < g.x + g.w; x += s) {
                if (Math.abs(g.dist(x, y) - level) > s * .8f) continue;
                float[] p = {x, y};
                snap(g, p, level);
                if (Math.abs(g.dist(p[0], p[1]) - level) < s * .5f) addSpaced(out, start, p, step * .93f);
            }
    }

    private static void snap(FireworkFont.Glyph g, float[] p, float level) {
        for (int i = 0; i < 2; i++) {
            float dx = g.dist(p[0] + .5f, p[1]) - g.dist(p[0] - .5f, p[1]), dy = g.dist(p[0], p[1] + .5f) - g.dist(p[0], p[1] - .5f);
            float l = (float) Math.hypot(dx, dy);
            if (l < .3f) return;
            float e = level - g.dist(p[0], p[1]);
            p[0] += dx / l * e; p[1] += dy / l * e;
        }
    }

    private static void addSpaced(List<float[]> out, int start, float[] p, float min) {
        for (int i = out.size() - 1; i >= start; i--) {
            float dx = out.get(i)[0] - p[0], dy = out.get(i)[1] - p[1];
            if (dx * dx + dy * dy < min * min) return;
        }
        out.add(p);
    }

    private void addExtras(Design d, Random r, float maxDelay) {
        int a = d.colors().get(0), b = d.color2();
        float rad = Math.max(radius * .95f, margin * 1.3f);
        switch (d.extra()) {
            case Design.SPHERE, Design.WILLOW -> {
                boolean willow = d.extra() == Design.WILLOW;
                int n = willow ? 190 : 320;
                for (int i = 0; i < n; i++) {
                    float y = 1 - 2 * (i + .5f) / n, q = (float) Math.sqrt(1 - y * y);
                    double t = i * 2.399963;
                    float k = rad * (willow ? .85f + r.nextFloat() * .4f : .97f + r.nextFloat() * .06f);
                    P p = extra(willow ? 5 : 2, r, (float) Math.cos(t) * q * k, y * k * (willow ? .8f : 1f), (float) Math.sin(t) * q * k, 0);
                    p.color = willow ? mix(0xFFC24A, 0xFFE9A8, r.nextFloat()) : i % 2 == 0 ? a : b;
                    p.size = Math.max(spacing * 2f, rad * .032f);
                }
            }
            case Design.RING -> {
                float rx = width * .56f + margin * .95f, ry = height * .58f + margin * .85f;
                int n = (int) Math.min(520, Math.PI * (rx + ry) / (spacing * 1.25f));
                for (int i = 0; i < n; i++) {
                    double t = equalArc(i / (double) n, rx, ry);
                    P p = extra(3, r, (float) Math.cos(t) * rx, (float) Math.sin(t) * ry, 0, maxDelay * .6f);
                    p.color = mix(a, b, (float) (.5 + .5 * Math.sin(t * 2)));
                    p.size = spacing * 2.1f;
                    p.hue = i / (float) n;
                }
            }
            case Design.SPARKS -> {
                int groups = 9;
                int[] pal = {a, b, d.colors().get(1), 0xFFF2C0};
                for (int g = 0; g < groups; g++) {
                    double t = (g + r.nextFloat() * .5) / groups * Math.PI * 2;
                    float cx = (float) Math.cos(t) * (width / 2f + margin * 1.1f), cy = (float) Math.sin(t) * (height / 2f + margin);
                    float delay = 10 + g * 7 % 62 + r.nextFloat() * 5, br = margin * (.55f + r.nextFloat() * .4f);
                    pops.add(delay);
                    for (int i = 0; i < 46; i++) {
                        float y = 1 - 2 * (i + .5f) / 46, q = (float) Math.sqrt(1 - y * y);
                        double u = i * 2.399963;
                        P p = extra(4, r, cx + (float) Math.cos(u) * q * br, cy + y * br, (float) Math.sin(u) * q * br, delay);
                        p.ox = cx; p.oy = cy;
                        p.color = pal[g % pal.length];
                        p.size = spacing * 2f;
                    }
                }
            }
            default -> { }
        }
    }

    private static double equalArc(double u, float rx, float ry) {
        // Reparte los puntos del óvalo con separación pareja
        int n = 256;
        double total = 0, prev = 0;
        double[] s = new double[n + 1];
        for (int i = 1; i <= n; i++) {
            double t = i * 2 * Math.PI / n;
            total += Math.hypot(rx * (Math.cos(t) - Math.cos(prev)), ry * (Math.sin(t) - Math.sin(prev)));
            s[i] = total; prev = t;
        }
        double w = u * total;
        int i = 1;
        while (i < n && s[i] < w) i++;
        return (i - 1 + (w - s[i - 1]) / Math.max(1e-6, s[i] - s[i - 1])) * 2 * Math.PI / n;
    }

    private P extra(int kind, Random r, float x, float y, float z, float delay) {
        P p = new P();
        p.kind = kind; p.tx = x; p.ty = y; p.tz = z; p.delay = delay;
        p.seed = r.nextFloat(); p.stagger = r.nextFloat() * 8; p.hue = p.seed;
        points.add(p);
        return p;
    }

    public int count() { return points.size(); }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) {
        // Destello inicial
        if (age < 7 && design.reveal() == Design.BURST) {
            float f = 1 - age / 7f;
            float s = Math.max(margin * 2.4f, radius * 1.1f);
            sink.spark(0, 0, 0, 0, -s * (1.2f - f * .4f), mix(design.colors().get(0), 0xFFFFFF, .55f), f * f * .8f, 0);
        }
        for (int i = 0; i < points.size(); i++) {
            P p = points.get(i);
            int every = p.kind <= 1 ? skip : skipExtra;
            if (every > 1 && i % every != 0) continue;
            float grow = GROWTH[every];
            float a = age - p.delay;
            if (a < 0) continue;
            float end = p.kind <= 1 || p.kind == 3 ? textEnd + p.stagger : p.delay + (p.kind == 5 ? 30 : 16) + p.stagger;
            float fade = p.kind == 5 ? 48 : p.kind == 2 ? 24 : p.kind == 4 ? 16 : FADE;
            boolean moving = a < 18 || age > end;
            draw(p, age, a, end, fade, 1f, 0, grow, sink);
            if (trail > 0 && (design.trail() && moving || p.kind == 5)) {
                int n = p.kind == 5 ? 7 : p.kind <= 1 ? 3 : 4;
                float gap = p.kind == 5 ? 1.7f : .75f;
                for (int k = 1; k <= n; k += 3 - trail) {
                    float pa = a - k * gap;
                    if (pa <= 0) break;
                    draw(p, age - k * gap, pa, end, fade, .42f * (1 - k / (n + 1f)), k, grow, sink);
                }
            }
        }
    }

    private void draw(P p, float age, float a, float end, float fade, float mul, int ghost, float grow, Sink sink) {
        float x, y, z, bright = mul, drop = 0, sizeMul = 1 - ghost * .07f;
        if (design.reveal() == Design.WRITE && p.kind <= 1) {
            // Cada chispa aparece en su sitio con un pequeño salto
            float e = ease(a / 9f);
            float jump = (1 - e) * margin * .28f;
            float ang = p.seed * 6.283f;
            x = p.tx + (float) Math.cos(ang) * jump; y = p.ty + (float) Math.sin(ang) * jump; z = p.tz;
            sizeMul *= 1 + Math.max(0, 1 - a / 7f) * 1.1f;
        } else {
            float g = p.kind == 5 ? 26 : GROW + p.seed * 3;
            float e = ease(a / g);
            x = p.ox + (p.tx - p.ox) * e; y = p.oy + (p.ty - p.oy) * e; z = p.tz * e;
        }
        float f = age - end;
        if (p.kind == 5) drop = .0032f * a * a * Math.min(1.6f, radius / 14f + .35f);
        if (p.kind == 2 || p.kind == 4) drop = .0022f * a * a;
        if (f > 0) {
            float q = f / fade;
            if (q >= 1) return;
            if (p.kind <= 1 || p.kind == 3) {
                drop += .0042f * f * f * (.6f + p.seed * .8f) * Math.min(1.6f, margin / 6f + .3f);
                x += (p.seed - .5f) * f * .035f * margin / 5f;
            }
            bright *= (float) Math.pow(1 - q, 1.35);
        }
        // Titileo: suave mientras el texto se lee, fuerte al apagarse
        if (design.twinkle()) {
            float h = hash((int) (age * .55f + p.seed * 97), p.seed);
            bright *= f > 0 ? (h > .45f ? 1.35f : .15f) : a > GROW ? .74f + .42f * h : 1f;
        } else if (a > GROW) bright *= .93f + .07f * (float) Math.sin(age * .35f + p.seed * 6.28f);

        int c = design.mode() == Design.RAINBOW && p.kind != 1 && p.kind != 5 && !p.art ? hsv(p.hue * .9f - age * .007f, .82f, 1f) : p.color;
        if (p.kind != 5) {
            float from = end - 16;
            if (age > from) c = mix(c, design.fade(), Math.min(1, (age - from) / 26f));
        } else if (f > 0) c = mix(c, 0xFF6A1F, Math.min(1, f / fade));
        float hot = Math.max(0, 1 - a / 9f);
        c = mix(c, 0xFFFFFF, hot * .75f);
        sink.spark(x, y, z, drop, p.size * grow * sizeMul * (1 + hot * .35f), c, bright, ghost == 0 ? (p.art ? .08f : .55f) + .45f * hot : 0);
    }

    /** Salida rápida que se frena. Ya quieta no hace falta recalcularla. */
    private static float ease(float t) { return t >= 1 ? SETTLED : 1 - (float) Math.pow(2, -9 * t); }

    private static float hash(int i, float s) {
        int h = i * 374761393 + Float.floatToIntBits(s) * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0, Math.min(1, t));
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int l = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return r << 16 | g << 8 | l;
    }

    public static int hsv(float h, float s, float v) {
        h = (h - (float) Math.floor(h)) * 6;
        int i = (int) h;
        float f = h - i, p = v * (1 - s), q = v * (1 - s * f), t = v * (1 - s * (1 - f));
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    public static float[] toHsv(int c) {
        float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
        float mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b)), d = mx - mn, h = 0;
        if (d > 0) h = mx == r ? ((g - b) / d + 6) % 6 : mx == g ? (b - r) / d + 2 : (r - g) / d + 4;
        return new float[]{h / 6f, mx == 0 ? 0 : d / mx, mx};
    }
}
