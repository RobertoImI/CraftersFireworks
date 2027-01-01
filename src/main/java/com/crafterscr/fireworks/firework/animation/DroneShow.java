package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Design;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Show de drones: despegan en formación, arman una figura, se transforman en la siguiente y vuelven a bajar.
 * Mientras siguen en el aire se les pueden agregar más figuras con join(), y los mismos drones pasan a formarlas.
 * El vuelo se divide en tramos y la posición de cada dron sale de una fórmula. El origen es el centro de la primera figura.
 */
public final class DroneShow extends Anim {
    private static final float STAGGER = 16;

    /** Lugar y luz de un dron. */
    private record Spot(float x, float y, float z, float size, int rgb, float hue, float light, float seed) {
        Spot move(float dx, float dy, float dz) { return new Spot(x + dx, y + dy, z + dz, size, rgb, hue, light, seed); }
        Spot off() { return new Spot(x, y, z, size, rgb, hue, 0, seed); }
    }

    private enum Kind { UP, MORPH, DOWN }

    /** Viaje de una formación a otra, que empieza en start y dura time. Después la figura se queda hold ticks. */
    private record Leg(Kind kind, float start, float time, float hold, Spot[] from, Spot[] to, boolean trails, boolean twinkle, float sway) {
        float rest() { return start + time + hold; }
    }

    private final Design design;
    /** Las figuras propias de este diseño, centradas. */
    private final List<Spot[]> parts;
    private final List<Leg> legs = new ArrayList<>();
    /** Aterrizaje: siempre es el último tramo, hasta que llega otra figura. */
    private Leg landing;
    // Resultado de place()
    private float px, py, pz, light, size;
    private int color;

    DroneShow(Design d, long seed) {
        this(d, new ArrayList<>());
        List<Burst> figures = new ArrayList<>();
        if (d.reveal() == Design.BURST) figures.add(Burst.coarse(d, seed));
        else {
            if (!d.art().isEmpty()) figures.add(Burst.coarse(d.part(-1), seed));
            for (int i = 0; i < Design.MAX_LINES; i++) if (!d.lines().get(i).isBlank()) figures.add(Burst.coarse(d.part(i), seed));
            if (figures.isEmpty()) figures.add(Burst.coarse(d, seed));
        }
        grain = 99;
        for (Burst b : figures) {
            grain = Math.min(grain, b.grain);
            width = Math.max(width, b.width);
            height = Math.max(height, b.height);
            margin = Math.max(margin, b.margin * .6f);
            parts.add(spots(b));
        }
        begin();
    }

    private DroneShow(Design d, List<Spot[]> parts) {
        design = d;
        this.parts = parts;
        below = d.height();
    }

    /** Uno nuevo con las mismas figuras, al que se le pueden agregar más sin afectar a este. */
    public DroneShow copy() {
        DroneShow s = new DroneShow(design, parts);
        s.grain = grain;
        s.width = width;
        s.height = height;
        s.margin = margin;
        s.begin();
        return s;
    }

    private void begin() {
        fly(this, 0, 0, 0, 0, Kind.UP, pad(parts.get(0).length));
        land(0);
        settled = Design.climb(below) + 2;
    }

    /**
     * Los mismos drones siguen con las figuras de otro diseño, en cuanto terminen de mostrar la actual.
     * at = momento en que se agrega; stay = ticks que deben esperar arriba después de eso por si viene otra.
     */
    public void join(DroneShow next, float at, float dx, float dy, float dz, float stay) {
        Leg last = legs.get(legs.size() - 1);
        if (at < landing.start) fly(next, Math.max(at, last.rest()), dx, dy, dz, Kind.MORPH, last.to);
        else {
            // Ya iban bajando: vuelven a subir desde donde estén
            Spot[] now = at < life ? snapshot(at) : pad(next.parts.get(0).length);
            legs.add(landing);
            fly(next, at, dx, dy, dz, at < life ? Kind.MORPH : Kind.UP, now);
        }
        grain = Math.min(grain, next.grain);
        width = Math.max(width, next.width + Math.abs(dx) * 2);
        height = Math.max(height, next.height + Math.abs(dy) * 2);
        margin = Math.max(margin, next.margin);
        land(at + stay);
    }

    /** Se quedan arriba hasta ese momento, aunque terminen antes de mostrar su figura. */
    public void hover(float until) { land(until); }

    /** Cuántas figuras faltan por formar. */
    public int waiting(float age) { return (int) legs.stream().filter(l -> l.start > age).count(); }

    private void fly(DroneShow s, float start, float dx, float dy, float dz, Kind kind, Spot[] from) {
        for (Spot[] part : s.parts) {
            Spot[] to = new Spot[part.length];
            for (int i = 0; i < to.length; i++) to[i] = part[i].move(dx, dy, dz);
            Leg l = leg(kind, start, kind == Kind.UP ? Design.climb(below + dy) : Design.MORPH, s.design.hold() * 20f, from, to, s.design.trail(), s.design.twinkle(), Math.min(7, 1 + s.width * .12f));
            legs.add(l);
            from = to;
            start = l.rest();
            kind = Kind.MORPH;
        }
    }

    private void land(float earliest) {
        Leg last = legs.get(legs.size() - 1);
        float y = 0;
        for (Spot p : last.to) y += p.y / last.to.length;
        landing = leg(Kind.DOWN, Math.max(earliest, last.rest()), Design.climb(Math.max(0, below + y)), 0, last.to, pad(last.to.length), last.trails, false, last.sway);
        life = landing.start + landing.time + 6;
        weight = 0;
        for (Leg l : legs) weight = Math.max(weight, l.from.length * 3);
    }

    /** Empareja las dos formaciones. Si una tiene más drones, los que sobran viajan apagados detrás de otro. */
    private static Leg leg(Kind kind, float start, float time, float hold, Spot[] a, Spot[] b, boolean trails, boolean twinkle, float sway) {
        int n = Math.max(a.length, b.length);
        return new Leg(kind, start, time, hold, spread(a, n), spread(b, n), trails, twinkle, sway);
    }

    private static Spot[] spread(Spot[] in, int n) {
        if (in.length == n) return in;
        Spot[] out = new Spot[n];
        int before = -1;
        for (int i = 0; i < n; i++) {
            int k = (int) ((long) i * in.length / n);
            out[i] = k == before ? in[k].off() : in[k];
            before = k;
        }
        return out;
    }

    /** La formación en el piso. */
    private Spot[] pad(int count) {
        int rows = Math.max(2, (int) Math.sqrt(count / 4f)), columns = (count + rows - 1) / rows;
        Spot[] out = new Spot[count];
        for (int i = 0; i < count; i++)
            out[i] = new Spot((i / rows - (columns - 1) / 2f) * .9f, .3f - below, (i % rows - (rows - 1) / 2f) * .9f, .5f, 0xDDE8FF, -1, .35f, hash(i));
        return out;
    }

    /** Ordena los puntos de izquierda a derecha y de abajo arriba, para que al transformarse los drones casi no se crucen. */
    private static Spot[] spots(Burst figure) {
        List<Burst.Dot> in = new ArrayList<>(figure.dots());
        in.sort(Comparator.comparingDouble(Burst.Dot::x));
        int n = in.size(), strip = Math.max(1, (int) Math.sqrt(n / 2f));
        for (int i = 0; i < n; i += strip) in.subList(i, Math.min(n, i + strip)).sort(Comparator.comparingDouble(Burst.Dot::y));
        Spot[] out = new Spot[Math.max(1, n)];
        out[0] = new Spot(0, 0, 0, .4f, 0, -1, 0, 0);
        for (int i = 0; i < n; i++) {
            Burst.Dot p = in.get(i);
            out[i] = new Spot(p.x(), p.y(), 0, Math.max(.4f, figure.grain * 1.7f), p.rgb(), p.hue(), 1, hash(i));
        }
        return out;
    }

    private Leg current(float age) {
        if (age >= landing.start) return landing;
        for (int i = legs.size() - 1; i > 0; i--) if (legs.get(i).start <= age) return legs.get(i);
        return legs.get(0);
    }

    private Spot[] snapshot(float age) {
        Leg l = current(age);
        Spot[] out = new Spot[l.from.length];
        for (int i = 0; i < out.length; i++) {
            place(l, i, age, 0);
            out[i] = new Spot(px, py, pz, size, color, -1, light, l.to[i].seed);
        }
        return out;
    }

    @Override
    public void render(float age, Sink sink, int skip, int skipExtra, int trail) {
        if (age > life) return;
        Leg l = current(age);
        int count = l.from.length;
        float grow = Burst.GROWTH[Math.min(4, skip)], fade = Math.min(1, (life - age) / 8);
        boolean moving = age < l.start + l.time;
        int ghosts = l.trails && moving && count < 1500 ? trail * 2 : 0;
        for (int i = 0; i < count; i += skip)
            for (int g = 0; g <= ghosts; g++) {
                float u = place(l, i, age, g * .8f);
                if (g > 0 && (u <= 0 || u >= 1)) break;
                float b = light * fade;
                if (l.twinkle && !moving) b *= hash(i * 31 + (int) (age * .5f) * 977) > .88f ? 1.5f : .85f;
                if (b < .02f) continue;
                sink.spark(px, py, pz, 0, size * grow * (1 - g * .12f), color, b * (g == 0 ? 1 : .4f * (1 - g / (ghosts + 1f))), g == 0 ? .35f : 0);
            }
    }

    /** Calcula dónde está el dron i, old ticks antes de age. Devuelve su avance en el tramo, de 0 a 1. */
    private float place(Leg l, int i, float age, float old) {
        Spot a = l.from[i], b = l.to[i];
        float seed = hash(i), u = Math.max(0, Math.min(1, (age - l.start - old - seed * STAGGER) / (l.time - STAGGER)));
        // Al despegar primero suben y luego se abren; al aterrizar, al revés
        float ux = smooth(l.kind == Kind.UP ? (u - .2f) / .8f : l.kind == Kind.DOWN ? u / .8f : u), uy = smooth(l.kind == Kind.UP ? u / .85f : l.kind == Kind.DOWN ? (u - .15f) / .85f : u);
        float arc = (float) Math.sin(Math.PI * u), calm = .05f * (a.size + (b.size - a.size) * u);
        // Leve vaivén propio de cada lugar, como si los moviera el viento
        px = mix(a.x + calm * (float) Math.sin(age * .11f + a.seed * 40), b.x + calm * (float) Math.sin(age * .11f + b.seed * 40), ux);
        py = mix(a.y + calm * (float) Math.cos(age * .09f + a.seed * 70), b.y + calm * (float) Math.cos(age * .09f + b.seed * 70), uy) + arc * (seed - .5f) * l.sway * .35f;
        pz = mix(a.z, b.z, ux) + arc * (hash(i + 7777) - .5f) * 2 * l.sway;
        light = mix(a.light, b.light, u) * (1 - .35f * arc);
        size = mix(a.size, b.size, u);
        color = Burst.mix(color(a, age), color(b, age), u);
        return u;
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    private static int color(Spot s, float age) { return s.hue < 0 ? s.rgb : Burst.hsv(s.hue * .9f - age * .007f, .82f, 1); }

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
