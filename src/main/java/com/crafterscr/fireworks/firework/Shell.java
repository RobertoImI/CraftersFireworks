package com.crafterscr.fireworks.firework;

import java.util.ArrayList;
import java.util.List;

/** Fuego artificial normal de Minecraft: hasta 7 estrellas con forma, colores y efectos. */
public record Shell(List<Star> stars, int size, int height) implements Firework {
    public static final int MAX_STARS = 7, MAX_COLORS = 8, SHAPES = 11, VANILLA_SHAPES = 5, MAX_SIZE = 5;
    public static final int SMALL = 0, LARGE = 1, STAR = 2, CREEPER = 3, BURST = 4;
    /** Formas propias del mod. */
    public static final int WILLOW = 5, PALM = 6, CROSSETTE = 7, THUNDER = 8, SMOKE = 9, BEES = 10;
    /** Colores de los 16 tintes en los fuegos artificiales, en el orden de Minecraft. */
    public static final int[] DYES = {0xF0F0F0, 0xEB8844, 0xC354CD, 0x6689D3, 0xDECF2A, 0x41CD34, 0xD88198, 0x434343,
            0xABABAB, 0x287697, 0x7B2FBE, 0x253192, 0x51301A, 0x3B511A, 0xB3312C, 0x1E1B1B};

    /** colors y fades guardan números de tinte (0 a 15). */
    public record Star(int shape, List<Integer> colors, List<Integer> fades, boolean trail, boolean twinkle) {
        public Star {
            shape = Design.clamp(shape, 0, SHAPES - 1);
            colors = clean(colors);
            if (colors.isEmpty()) colors = List.of(0);
            fades = clean(fades);
        }

        private static List<Integer> clean(List<Integer> in) {
            return in.stream().map(c -> Design.clamp(c, 0, 15)).distinct().sorted().limit(MAX_COLORS).toList();
        }
    }

    public Shell {
        stars = List.copyOf(stars.size() > MAX_STARS ? stars.subList(0, MAX_STARS) : stars);
        if (stars.isEmpty()) stars = List.of(new Star(LARGE, List.of(14), List.of(), false, false));
        size = Design.clamp(size, 1, MAX_SIZE);
        height = Design.clamp(height, 8, 90);
    }

    /** Minecraft puede lanzarlo tal cual: tamaño original y solo sus 5 formas. */
    public boolean vanilla() { return size == 1 && stars.stream().allMatch(s -> s.shape() < VANILLA_SHAPES); }

    /** Duración de vuelo equivalente del cohete de Minecraft. */
    public int flightLevel() { return height > 55 ? 3 : height > 28 ? 2 : 1; }

    @Override
    public boolean smoke() { return stars.stream().allMatch(s -> s.shape() == SMOKE); }

    @Override
    public String title() { return ""; }

    @Override
    public boolean isBlank() { return false; }

    public static int nearestDye(int rgb) {
        int best = 0, bd = Integer.MAX_VALUE;
        for (int i = 0; i < 16; i++) {
            int r = (rgb >> 16 & 255) - (DYES[i] >> 16 & 255), g = (rgb >> 8 & 255) - (DYES[i] >> 8 & 255), b = (rgb & 255) - (DYES[i] & 255);
            int d = r * r + g * g + b * b;
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    public static Shell one(int shape, int size, int height, boolean trail, boolean twinkle, int fade, Integer... colors) {
        return new Shell(List.of(new Star(shape, List.of(colors), fade < 0 ? List.of() : List.of(fade), trail, twinkle)), size, height);
    }

    public static Shell classic() { return one(LARGE, 1, 24, true, false, 4, 14, 1); }
    public static Shell star() { return one(STAR, 2, 30, true, true, 0, 4, 1); }
    public static Shell creeper() { return one(CREEPER, 2, 30, false, false, 0, 5); }

    public static Shell willow() { return one(WILLOW, 2, 48, true, false, 1, 4, 1); }
    public static Shell palm() { return one(PALM, 2, 42, true, false, 4, 5, 13); }
    public static Shell crossette() { return one(CROSSETTE, 2, 38, true, false, -1, 3, 0); }
    public static Shell thunder() { return one(THUNDER, 2, 45, false, true, -1, 0); }
    public static Shell bees() { return one(BEES, 2, 34, false, true, -1, 4, 1); }
    public static Shell smokeBall() { return one(SMOKE, 2, 32, false, false, -1, 14, 4); }

    public static Shell grand() {
        List<Star> s = new ArrayList<>();
        s.add(new Star(LARGE, List.of(3, 9, 11), List.of(0), true, false));
        s.add(new Star(SMALL, List.of(2, 6), List.of(4), false, true));
        s.add(new Star(BURST, List.of(4), List.of(1), true, true));
        return new Shell(s, 3, 40);
    }
}
