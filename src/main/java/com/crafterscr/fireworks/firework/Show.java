package com.crafterscr.fireworks.firework;

import java.util.ArrayList;
import java.util.List;

/** Un espectáculo: pasos que se lanzan uno después de otro. */
public record Show(List<Step> steps, boolean loop, int timer) {
    public static final int MAX_STEPS = 40, MAX_COUNT = 9;
    public static final Show EMPTY = new Show(List.of(), false);

    /**
     * delay = medios segundos de espera antes de lanzar; spacing y side en bloques.
     * apart = si es de drones, sale con un grupo nuevo en vez de seguir con el que ya está volando.
     */
    public record Step(Firework firework, int delay, int count, int spacing, int side, boolean apart) {
        public Step(Firework firework, int delay, int count, int spacing, int side) { this(firework, delay, count, spacing, side, false); }

        public Step {
            delay = Design.clamp(delay, 0, 40);
            count = Design.clamp(count, 1, MAX_COUNT);
            spacing = Design.clamp(spacing, 2, 30);
            side = Design.clamp(side, -60, 60);
        }

        public boolean drones() { return firework instanceof Design d && d.drones() && !d.isBlank(); }

        /** Distancia lateral del cohete i. */
        public float offset(int i) { return side + (i - (count - 1) / 2f) * spacing; }
    }

    public Show(List<Step> steps, boolean loop) { this(steps, loop, 0); }

    /** timer = segundos de cuenta regresiva antes de comenzar; 0 = sin temporizador. */
    public Show {
        timer = Design.clamp(timer, 0, 600);
        steps = List.copyOf(steps.size() > MAX_STEPS ? steps.subList(0, MAX_STEPS) : steps);
    }

    /** Paso que hizo despegar a los drones del paso i. Es él mismo si no hay ninguno antes o si va aparte. */
    public int leader(int i) {
        int first = i;
        for (int k = 0; k <= i; k++) if (steps.get(k).drones() && (first == i || steps.get(k).apart())) first = k;
        return first;
    }

    /** Ticks desde el inicio hasta que se lanza cada paso. Una figura de drones espera a que la anterior termine de verse. */
    public int[] ticks() {
        int[] out = new int[steps.size()];
        int t = 0, free = -1;
        for (int i = 0; i < out.length; i++) {
            Step s = steps.get(i);
            t += s.delay() * 10;
            if (s.drones()) {
                boolean takeoff = free < 0 || s.apart();
                if (!takeoff) t = Math.max(t, free);
                free = t + ((Design) s.firework()).droneTime(takeoff);
            }
            out[i] = t;
        }
        return out;
    }

    /** Ticks que los drones del paso i deben quedarse arriba esperando su siguiente figura; 0 si es la última. copy = cuál de los grupos iguales. */
    public int stay(int i, int copy, int[] ticks) {
        int first = leader(i);
        for (int k = i + 1; k < steps.size(); k++)
            if (steps.get(k).drones() && steps.get(k).count() > copy && leader(k) == first) return ticks[k] - ticks[i] + 6;
        return 0;
    }

    /** Ticks hasta que se puede repetir sin encimar el final con el principio. */
    public int length(int[] ticks) {
        int end = 0;
        for (int i = 0; i < ticks.length; i++) {
            end = Math.max(end, ticks[i] + 100);
            if (steps.get(i).drones()) end = Math.max(end, ticks[i] + ((Design) steps.get(i).firework()).droneTime(true) + (int) Design.climb(90));
        }
        return end;
    }

    /** Primer color de un fuego artificial, para las listas. */
    public static int colorOf(Firework f) {
        return switch (f) {
            case Design d -> d.art().isEmpty() ? d.colors().get(0) : d.art().mainColor();
            case Shell s -> Shell.DYES[s.stars().get(0).colors().get(0)];
            case Ground g -> g.color();
        };
    }

    private static Step s(Firework f, int wait, int count, int spacing, int side) { return new Step(f, wait, count, spacing, side); }

    private static int pale(int c) { return (c >> 1 & 0x7F7F7F) + 0x7F7F7F; }

    private static int[] rainbow() { return new int[]{0xFF3B3B, 0xFF8A2B, 0xFFD54A, 0x3DDC5A, 0x2EC8E6, 0x4A6BFF, 0xFF4FD8}; }

    /** Muestra de noche, sin fechas: pasa por todo lo que brilla y deja el humo para el de día. */
    public static Show example() {
        List<Step> l = new ArrayList<>();
        // Apertura desde el suelo y cuenta regresiva
        l.add(s(Ground.preset(Ground.FOUNTAIN), 0, 4, 16, 0));
        l.add(s(Shell.one(Shell.LARGE, 1, 22, true, false, -1, 14, 1), 5, 3, 16, 0));
        for (int i = 3; i > 0; i--)
            l.add(s(Design.big("" + i, "", 5, i == 3 ? 0xFF5A4A : i == 2 ? 0xFFD54A : 0x5CF2FF, i == 3 ? 0xFFB03A : i == 2 ? 0xFF8A2B : 0x4DFF9A, 0, 0, 10, 1, 30), 4, 1, 10, 0));
        l.add(s(Design.welcome(), 4, 1, 10, 0));
        l.add(s(Ground.preset(Ground.MINE), 2, 5, 13, 0));
        // Las formas de siempre
        l.add(s(Shell.one(Shell.LARGE, 2, 50, true, false, 0, 14, 4), 9, 3, 28, 0));
        l.add(s(Shell.star(), 4, 2, 30, 0));
        l.add(s(Shell.creeper(), 4, 1, 10, 0));
        l.add(s(Shell.one(Shell.BURST, 3, 24, true, true, 1, 4, 0), 4, 4, 22, 0));
        // Las del mod
        l.add(s(Shell.crossette(), 5, 3, 28, 0));
        l.add(s(Shell.palm(), 5, 3, 30, 0));
        l.add(s(Shell.bees(), 5, 4, 22, 0));
        l.add(s(Design.drawing(Art.heart(), 20, Design.SPHERE), 9, 1, 10, 0));
        l.add(s(Ground.preset(Ground.FLARE), 2, 6, 10, 0));
        // Desde el suelo
        l.add(s(Ground.preset(Ground.WHEEL), 9, 2, 30, 0));
        l.add(s(Ground.preset(Ground.BATTERY), 6, 1, 10, 0));
        l.add(s(Ground.preset(Ground.CANDLE), 6, 4, 18, 0));
        l.add(s(Design.congrats(), 8, 1, 10, 0));
        // Pausa tranquila: los mismos drones forman cada figura
        l.add(s(Design.droneText("¡Hola!", 0x5CF2FF, 0xFF4FD8, 3), 16, 1, 10, 0));
        l.add(s(Ground.preset(Ground.FOUNTAIN).colors(0x5CF2FF, 0xFF4FD8).size(5, 5, 12), 6, 2, 30, 0));
        l.add(s(Design.droneArt(Art.flower(), 24, 3), 0, 1, 10, 0));
        l.add(s(Design.droneText("Disfruten", 0xFFD54A, 0xFF4FD8, 3), 0, 1, 10, 0));
        l.add(s(Design.droneArt(Art.heart(), 20, 2), 0, 1, 10, 0));
        // Gran final
        l.add(s(Ground.preset(Ground.CASCADE).size(14, 40, 9), 10, 1, 10, 0));
        l.add(s(Shell.one(Shell.WILLOW, 3, 56, true, false, 1, 4), 5, 3, 30, 0));
        l.add(s(Design.party(), 9, 1, 10, 0));
        l.add(s(Shell.one(Shell.SMALL, 2, 18, false, true, -1, 5, 9), 11, 7, 12, 0));
        l.add(s(Ground.preset(Ground.MINE).colors(0x5CF2FF, 0xFF4FD8).size(20, 9, 2), 2, 6, 12, 0));
        l.add(s(Shell.grand(), 2, 3, 30, 0));
        l.add(s(Shell.one(Shell.PALM, 3, 54, true, false, 4, 1, 4), 3, 2, 30, 0));
        l.add(s(Shell.one(Shell.LARGE, 3, 46, true, true, 4, 10, 2), 3, 4, 28, 0));
        l.add(s(Shell.one(Shell.WILLOW, 5, 66, true, false, 1, 4), 3, 1, 10, 0));
        l.add(s(Shell.thunder(), 5, 3, 28, 0));
        l.add(s(Shell.thunder(), 1, 4, 22, 0));
        l.add(s(Design.big("¡Gracias", "por venir!", 0, 0x5CF2FF, 0x9B6BFF, Design.LETTERS, Design.SPARKS, 6, 5, 36), 9, 1, 10, 0));
        l.add(s(Ground.preset(Ground.CONFETTI), 5, 4, 15, 0));
        return new Show(l, false);
    }

    /** Muestra para eventos con sol: solo lo que se aprecia de día, que es el humo, el confeti y los truenos. */
    public static Show day() {
        List<Step> l = new ArrayList<>();
        int[] c = rainbow();
        // Un arcoíris de botes que se encienden uno tras otro
        for (int i = 0; i < 7; i++) l.add(s(Ground.preset(Ground.SMOKE).colors(c[i], pale(c[i])).size(12, 4, 14), i == 0 ? 0 : 1, 1, 10, (i - 3) * 9));
        l.add(s(Ground.preset(Ground.CONFETTI), 4, 2, 30, 0));
        // El humo tarda en irse: cada letrero espera a que el anterior se deshaga
        l.add(s(Design.smokeText("¡Bienvenidos!", 0xFF4FD8, 0x4A5BFF, Design.BURST, 5), 3, 1, 10, 0));
        l.add(s(Ground.preset(Ground.CONFETTI).size(18, 16, 5), 16, 3, 18, 0));
        // Bolas de color, de los lados al centro
        for (int side = -40; side <= 40; side += 80) l.add(s(Shell.one(Shell.SMOKE, 2, 32, false, false, -1, 14, 1), side < 0 ? 14 : 0, 1, 10, side));
        l.add(s(Shell.one(Shell.SMOKE, 2, 42, false, false, -1, 3, 0), 2, 2, 28, 0));
        // Un sol que sale del suelo, sin cohete
        l.add(s(Design.smokeArt(Art.sun(), 24, Design.RISE, 5), 11, 1, 10, 0));
        l.add(s(Ground.preset(Ground.SMOKE).colors(0xFFD54A, 0xFF8A2B).size(9, 4, 10), 4, 2, 30, 0));
        l.add(s(Design.smokeText("¡Felicidades!", 0xFF8A2B, 0xFF4FD8, Design.LETTERS, 4), 28, 1, 10, 0));
        l.add(s(Ground.preset(Ground.CONFETTI), 18, 4, 15, 0));
        l.add(s(Design.smokeArt(Art.heart(), 22, Design.BURST, 4), 18, 1, 10, 0));
        // Final
        l.add(s(Ground.preset(Ground.SMOKE).colors(0xFF4FD8, 0x4A6BFF).size(14, 6, 16), 18, 5, 14, 0));
        l.add(s(Ground.preset(Ground.CONFETTI).size(20, 16, 10), 6, 5, 16, 0));
        for (int i = 0; i < 5; i++) l.add(s(Shell.one(Shell.SMOKE, 2, 34 + (2 - Math.abs(i - 2)) * 7, false, false, -1, new int[]{14, 1, 4, 5, 3}[i]), i == 0 ? 4 : 1, 1, 10, (i - 2) * 26));
        l.add(s(Shell.thunder(), 5, 3, 28, 0));
        l.add(s(Shell.thunder(), 1, 2, 30, 0));
        l.add(s(Design.smokeText("¡Gracias!", 0xFFFFFF, 0xFFFFFF, Design.WRITE, 6), 10, 1, 10, 0));
        return new Show(l, false);
    }
}
