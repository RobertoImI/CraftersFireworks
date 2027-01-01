package com.crafterscr.fireworks.firework;

import java.util.ArrayList;
import java.util.List;

/** Un espectáculo: pasos que se lanzan uno después de otro. */
public record Show(List<Step> steps, boolean loop, int timer) {
    public static final int MAX_STEPS = 40, MAX_COUNT = 9;
    public static final Show EMPTY = new Show(List.of(), false);

    /** delay = medios segundos de espera antes de lanzar; spacing y side en bloques. */
    public record Step(Firework firework, int delay, int count, int spacing, int side) {
        public Step {
            delay = Design.clamp(delay, 0, 40);
            count = Design.clamp(count, 1, MAX_COUNT);
            spacing = Design.clamp(spacing, 2, 30);
            side = Design.clamp(side, -60, 60);
        }

        /** Distancia lateral del cohete i. */
        public float offset(int i) { return side + (i - (count - 1) / 2f) * spacing; }
    }

    public Show(List<Step> steps, boolean loop) { this(steps, loop, 0); }

    /** timer = segundos de cuenta regresiva antes de comenzar; 0 = sin temporizador. */
    public Show {
        timer = Design.clamp(timer, 0, 600);
        steps = List.copyOf(steps.size() > MAX_STEPS ? steps.subList(0, MAX_STEPS) : steps);
    }

    /** Ticks desde el inicio hasta que se lanza el paso i. */
    public int launchTick(int i) {
        int t = 0;
        for (int k = 0; k <= i; k++) t += steps.get(k).delay() * 10;
        return t;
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

    /** Espectáculo de muestra, sin fechas: sirve para cualquier ocasión. */
    public static Show example() {
        List<Step> l = new ArrayList<>();
        l.add(s(Shell.one(Shell.LARGE, 1, 22, true, false, -1, 14, 1), 0, 3, 14, 0));
        l.add(s(Shell.one(Shell.BURST, 2, 26, true, true, -1, 4), 2, 2, 30, 0));
        l.add(s(Design.big("3", "", 5, 0xFF5A4A, 0xFFB03A, 0, 0, 10, 1, 30), 5, 1, 10, 0));
        l.add(s(Design.big("2", "", 5, 0xFFD54A, 0xFF8A2B, 0, 0, 10, 1, 30), 4, 1, 10, 0));
        l.add(s(Design.big("1", "", 5, 0x5CF2FF, 0x4DFF9A, 0, 0, 10, 1, 30), 4, 1, 10, 0));
        l.add(s(Design.welcome(), 4, 1, 10, 0));
        l.add(s(Ground.preset(Ground.FOUNTAIN), 1, 5, 9, 0));
        l.add(s(Shell.one(Shell.LARGE, 2, 52, true, false, 0, 14, 4), 1, 5, 22, 0));
        l.add(s(Shell.one(Shell.LARGE, 2, 20, true, true, 4, 10, 2), 4, 2, 30, -34));
        l.add(s(Shell.one(Shell.LARGE, 2, 20, true, true, 4, 9, 3), 1, 2, 30, 34));
        l.add(s(Shell.star(), 5, 3, 26, 0));
        l.add(s(Ground.preset(Ground.WHEEL), 0, 2, 30, 0));
        l.add(s(Shell.one(Shell.SMALL, 2, 16, false, true, -1, 5, 9), 3, 7, 12, 0));
        l.add(s(Design.big("¡Gracias", "por venir!", 0, 0x5CF2FF, 0x9B6BFF, Design.LETTERS, Design.SPARKS, 6, 4, 36), 4, 1, 10, 0));
        l.add(s(Ground.preset(Ground.CASCADE).size(12, 40, 9), 7, 1, 10, 0));
        l.add(s(Shell.one(Shell.BURST, 3, 22, true, true, 1, 4, 0), 4, 5, 20, 0));
        l.add(s(Ground.preset(Ground.MINE), 1, 5, 11, 0));
        l.add(s(Shell.grand(), 3, 3, 30, 0));
        l.add(s(Ground.preset(Ground.CANDLE), 0, 4, 16, 0));
        l.add(s(Shell.palm(), 3, 2, 30, 0));
        l.add(s(Shell.one(Shell.WILLOW, 4, 60, true, false, 1, 4), 3, 1, 10, 0));
        l.add(s(Shell.thunder(), 4, 3, 26, 0));
        return new Show(l, false);
    }

    /** Muestra para eventos con sol: humo de colores, que sí se aprecia de día. */
    public static Show day() {
        List<Step> l = new ArrayList<>();
        int[][] c = {{0xFF3B3B, 0xFF8A2B}, {0xFFD54A, 0xFFF3B0}, {0x3DFF6E, 0x2EE6C5}, {0x4AA3FF, 0x3A5BFF}, {0xFF4FD8, 0x9B6BFF}};
        for (int i = 0; i < 5; i++) l.add(s(Ground.preset(Ground.SMOKE).colors(c[i][0], c[i][1]), i == 0 ? 0 : 1, 1, 10, (i - 2) * 11));
        l.add(s(Shell.one(Shell.SMOKE, 2, 34, false, false, -1, 14, 1), 5, 2, 30, 0));
        l.add(s(Shell.one(Shell.SMOKE, 3, 46, false, false, -1, 3, 11), 4, 1, 10, 0));
        l.add(s(Shell.one(Shell.SMOKE, 2, 30, false, false, -1, 4, 5), 4, 3, 26, 0));
        l.add(s(Shell.one(Shell.SMOKE, 3, 42, false, false, -1, 2, 10, 6), 5, 2, 30, 0));
        l.add(s(Shell.thunder(), 4, 2, 30, 0));
        return new Show(l, false);
    }
}
