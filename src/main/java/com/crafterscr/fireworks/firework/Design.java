package com.crafterscr.fireworks.firework;

import java.util.ArrayList;
import java.util.List;

/** Todo lo que define un texto o dibujo en el cielo, hecho con chispas, drones o humo. No depende de Minecraft. */
public record Design(List<String> lines, int font, int weight, boolean hollow,
                     int mode, List<Integer> colors, int color2, int fade, boolean outline, int outlineColor,
                     int reveal, int extra, boolean trail, boolean twinkle,
                     int size, int detail, int hold, int height, boolean faceViewer, boolean pixel,
                     Art art, int artSize, int style) implements Firework {

    public static final int MAX_LINES = 3, MAX_CHARS = 24;
    public static final int FONTS = 9, MODES = 4, REVEALS = 3, EXTRAS = 5;
    public static final int SOLID = 0, GRAD_V = 1, GRAD_H = 2, RAINBOW = 3;
    public static final int BURST = 0, LETTERS = 1, WRITE = 2;
    /** Solo para el humo: sale del suelo, sin cohete, y arriba forma la figura. */
    public static final int RISE = 3;
    /** Ticks que tardan los drones en pasar de una figura a otra. */
    public static final int MORPH = 46;
    /** De qué está hecha la figura. */
    public static final int STYLES = 3, FIRE = 0, DRONES = 1, SMOKE = 2;
    public static final int NONE = 0, SPHERE = 1, RING = 2, SPARKS = 3, WILLOW = 4;

    /** Diseño sin dibujo. */
    public Design(List<String> lines, int font, int weight, boolean hollow, int mode, List<Integer> colors, int color2, int fade,
                  boolean outline, int outlineColor, int reveal, int extra, boolean trail, boolean twinkle,
                  int size, int detail, int hold, int height, boolean faceViewer, boolean pixel) {
        this(lines, font, weight, hollow, mode, colors, color2, fade, outline, outlineColor, reveal, extra, trail, twinkle,
                size, detail, hold, height, faceViewer, pixel, Art.EMPTY, 16, FIRE);
    }

    public static Design drawing(Art art, int artSize, int extra) {
        return new Design(List.of("", "", ""), 5, 3, false, SOLID, List.of(0xFFFFFF, 0xFFFFFF, 0xFFFFFF), 0xFFD54A, 0xFFFFFF, false, 0xFFFFFF,
                BURST, extra, true, true, 5, 3, 4, 34, true, true, art, artSize, FIRE);
    }

    public Design style(int s) {
        return new Design(lines, font, weight, hollow, mode, colors, color2, fade, outline, outlineColor, reveal, extra, trail, twinkle,
                size, detail, hold, height, faceViewer, pixel, art, artSize, s);
    }

    /** Solo una parte, para los drones que van formando una figura tras otra: -1 = el dibujo, 0 a 2 = esa línea. */
    public Design part(int i) {
        return new Design(i < 0 ? List.of() : List.of(lines.get(i)), font, weight, hollow, mode, i < 0 ? colors : List.of(colors.get(i)), color2, fade, outline, outlineColor,
                reveal, extra, trail, twinkle, size, detail, hold, height, faceViewer, pixel, i < 0 ? art : Art.EMPTY, artSize, style);
    }

    /** Limpia y limita todos los valores: también protege al servidor de datos raros. */
    public Design {
        List<String> l = new ArrayList<>();
        for (String s : lines) {
            if (l.size() == MAX_LINES) break;
            StringBuilder b = new StringBuilder();
            s.codePoints().filter(c -> c >= 32 && c != 127).limit(MAX_CHARS).forEach(b::appendCodePoint);
            l.add(b.toString());
        }
        while (l.size() < MAX_LINES) l.add("");
        lines = List.copyOf(l);
        List<Integer> c = new ArrayList<>();
        for (int i = 0; i < MAX_LINES; i++) c.add((i < colors.size() ? colors.get(i) : 0xFFFFFF) & 0xFFFFFF);
        colors = List.copyOf(c);
        font = clamp(font, 0, FONTS - 1);
        weight = clamp(weight, 1, 5);
        mode = clamp(mode, 0, MODES - 1);
        color2 &= 0xFFFFFF;
        fade &= 0xFFFFFF;
        outlineColor &= 0xFFFFFF;
        extra = clamp(extra, 0, EXTRAS - 1);
        size = clamp(size, 2, 16);
        detail = clamp(detail, 1, 5);
        hold = clamp(hold, 1, 10);
        height = clamp(height, 8, 90);
        artSize = clamp(artSize, 4, 48);
        style = clamp(style, 0, STYLES - 1);
        reveal = clamp(reveal, 0, style == SMOKE ? RISE : REVEALS - 1);
    }

    public static int clamp(int v, int a, int b) { return Math.max(a, Math.min(b, v)); }

    public boolean drones() { return style == DRONES; }

    /** Cuántas figuras forman los drones: todo junto, o el dibujo y cada línea por separado. */
    public int figures() {
        return reveal == BURST ? 1 : Math.max(1, (art.isEmpty() ? 0 : 1) + (int) lines.stream().filter(s -> !s.isBlank()).count());
    }

    /** Ticks que tardan los drones en subir a una altura, o en bajar de ella. */
    public static float climb(float height) { return 42 + height * .7f; }

    /** Ticks desde que empiezan a moverse hasta que terminan de mostrar la última figura. */
    public int droneTime(boolean takeoff) {
        int n = figures();
        return (int) Math.ceil((takeoff ? climb(height) : MORPH) + n * hold * 20 + (n - 1) * MORPH);
    }

    @Override
    public boolean launched() { return !drones() && !(smoke() && reveal == RISE); }

    @Override
    public boolean smoke() { return style == SMOKE; }

    public boolean isBlank() { return lines.stream().allMatch(String::isBlank) && art.isEmpty(); }

    public String title() {
        StringBuilder b = new StringBuilder();
        for (String s : lines) if (!s.isBlank()) b.append(b.isEmpty() ? "" : " ").append(s.trim());
        return b.toString();
    }

    // ---- Diseños listos ----
    public static Design welcome() {
        return new Design(List.of("¡Bienvenidos!", "", ""), 0, 3, false, GRAD_V, List.of(0xFFD54A, 0xFFF3B0, 0xFFFFFF), 0xFF5A1F, 0xFF3B6B,
                false, 0xFFFFFF, BURST, WILLOW, true, true, 6, 3, 4, 34, true, false);
    }
    public static Design congrats() {
        return new Design(List.of("¡Felicidades!", "", ""), 3, 3, false, GRAD_H, List.of(0xFF6FC8, 0x5CF2FF, 0xFFFFFF), 0x9B6BFF, 0xFFD54A,
                false, 0xFFFFFF, LETTERS, SPARKS, true, true, 7, 3, 4, 34, true, false);
    }
    public static Design crafters() {
        return new Design(List.of("Crafters CR", "", ""), 1, 2, false, GRAD_H, List.of(0x5CF2FF, 0x4DFF9A, 0xFFFFFF), 0x9B6BFF, 0x3A6BFF,
                false, 0xFFFFFF, LETTERS, RING, true, false, 6, 3, 4, 34, true, false);
    }
    public static Design big(String a, String b, int font, int c1, int c2, int reveal, int extra, int size, int hold, int height) {
        return new Design(List.of(a, b, ""), font, 3, false, GRAD_V, List.of(c1, c1, c1), c2, c2, false, 0xFFFFFF, reveal, extra, true, true, size, 3, hold, height, true, font >= 4);
    }
    /** Corazón que se convierte en dos mensajes, uno tras otro. */
    public static Design droneShow() {
        return new Design(List.of("¡Hola!", "Bienvenidos", ""), 1, 3, false, GRAD_H, List.of(0x5CF2FF, 0xFFD54A, 0xFFFFFF), 0xFF4FD8, 0xFFFFFF,
                false, 0xFFFFFF, LETTERS, NONE, true, false, 6, 3, 4, 34, true, false, Art.heart(), 20, DRONES);
    }
    public static Design droneText(String text, int c1, int c2, int hold) {
        return new Design(List.of(text, "", ""), 1, 3, false, GRAD_H, List.of(c1, c1, c1), c2, 0xFFFFFF,
                false, 0xFFFFFF, LETTERS, NONE, true, false, 6, 3, hold, 34, true, false, Art.EMPTY, 16, DRONES);
    }
    public static Design droneArt(Art art, int size, int hold) {
        return new Design(List.of(), 1, 3, false, SOLID, List.of(), 0xFFFFFF, 0xFFFFFF,
                false, 0xFFFFFF, LETTERS, NONE, true, false, 6, 3, hold, 34, true, false, art, size, DRONES);
    }
    public static Design smokeText() { return smokeText("¡Bienvenidos!", 0xFF4FD8, 0x4A5BFF, BURST, 6); }
    public static Design smokeText(String text, int c1, int c2, int reveal, int hold) {
        return new Design(List.of(text, "", ""), 1, 3, false, c1 == c2 ? RAINBOW : GRAD_H, List.of(c1, c1, c1), c2, 0xFFFFFF,
                false, 0xFFFFFF, reveal, NONE, false, false, 8, 3, hold, 32, true, false, Art.EMPTY, 16, SMOKE);
    }
    public static Design smokeArt(Art art, int size, int reveal, int hold) {
        return new Design(List.of(), 1, 3, false, SOLID, List.of(), 0xFFFFFF, 0xFFFFFF,
                false, 0xFFFFFF, reveal, NONE, false, false, 8, 3, hold, 32, true, false, art, size, SMOKE);
    }
    public static Design party() {
        return new Design(List.of("★ FIESTA ★", "", ""), 1, 3, false, RAINBOW, List.of(0xFFFFFF, 0xFFFFFF, 0xFFFFFF), 0xFF4FD8, 0xFFFFFF,
                true, 0xFFFFFF, BURST, SPHERE, true, true, 9, 3, 4, 38, true, false);
    }
}
