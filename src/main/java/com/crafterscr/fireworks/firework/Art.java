package com.crafterscr.fireworks.firework;

import java.util.Arrays;

/** Dibujo en cuadrícula de n x n. Cada celda es un dígito hexadecimal: 0 = vacía, 1 a 15 = color de la paleta. */
public record Art(int n, String cells) {
    public static final int[] SIZES = {16, 24, 32};
    /** Colores vivos: el fuego suma luz, así que los tonos oscuros casi no se verían. El 0 es "vacío". */
    public static final int[] PALETTE = {0, 0xFFFFFF, 0xAEB8C6, 0x69758A, 0xFF3B3B, 0xFF8A2B, 0xFFD54A, 0xFFF3B0, 0xA8FF3E,
            0x22C24A, 0x2EE6C5, 0x4AA3FF, 0x3A5BFF, 0x9B6BFF, 0xFF4FD8, 0xA8622F};
    public static final Art EMPTY = new Art(24, "");

    public Art {
        n = n <= 16 ? 16 : n <= 24 ? 24 : 32;
        char[] c = new char[n * n];
        Arrays.fill(c, '0');
        for (int i = 0; i < Math.min(c.length, cells.length()); i++) if (Character.digit(cells.charAt(i), 16) > 0) c[i] = Character.toLowerCase(cells.charAt(i));
        cells = new String(c);
    }

    public int at(int x, int y) { return x < 0 || y < 0 || x >= n || y >= n ? 0 : Character.digit(cells.charAt(y * n + x), 16); }

    public boolean isEmpty() {
        for (int i = 0; i < cells.length(); i++) if (cells.charAt(i) != '0') return false;
        return true;
    }

    /** Primer color del dibujo, para identificarlo en las listas. */
    public int mainColor() {
        for (int i = 0; i < cells.length(); i++) if (cells.charAt(i) != '0') return PALETTE[Character.digit(cells.charAt(i), 16)];
        return 0xFFFFFF;
    }

    /** x mínima, y mínima, x máxima, y máxima de lo pintado. */
    public int[] bounds() {
        int[] b = {n, n, -1, -1};
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++)
                if (at(x, y) != 0) { b[0] = Math.min(b[0], x); b[1] = Math.min(b[1], y); b[2] = Math.max(b[2], x); b[3] = Math.max(b[3], y); }
        return b;
    }

    /** Cambia el tamaño de la cuadrícula dejando el dibujo centrado. */
    public Art resize(int size) {
        int off = (size - n) / 2;
        return make(size, (x, y) -> at(x - off, y - off));
    }

    public static int nearest(int rgb) {
        int best = 1;
        long bd = Long.MAX_VALUE;
        for (int i = 1; i < PALETTE.length; i++) {
            long r = (rgb >> 16 & 255) - (PALETTE[i] >> 16 & 255), g = (rgb >> 8 & 255) - (PALETTE[i] >> 8 & 255), b = (rgb & 255) - (PALETTE[i] & 255);
            long d = 3 * r * r + 4 * g * g + 2 * b * b;
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    public interface Painter { int color(int x, int y); }

    public static Art make(int n, Painter p) {
        StringBuilder s = new StringBuilder(n * n);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) s.append(Character.forDigit(p.color(x, y), 16));
        return new Art(n, s.toString());
    }

    // ---- Ejemplos ----
    public static Art flower() {
        return make(24, (x, y) -> {
            double dx = x - 11.5, dy = y - 8;
            if (dx * dx + dy * dy < 6.5) return 6;
            for (int i = 0; i < 6; i++) {
                double a = i * Math.PI / 3, px = dx - Math.sin(a) * 4.9, py = dy - Math.cos(a) * 4.9;
                if (px * px + py * py < 7.2) return 14;
            }
            if (Math.abs(dx) < 1 && y > 8) return 9;
            double lx = Math.abs(dx) - 4.2, ly = y - 18.5 + Math.abs(dx) * .45;
            return lx * lx / 12 + ly * ly / 2.6 < 1 ? 9 : 0;
        });
    }

    public static Art heart() {
        return make(24, (x, y) -> {
            double a = (x - 11.5) / 9.2, b = (11 - y) / 9.2, q = a * a + b * b - 1;
            return q * q * q - a * a * b * b * b < 0 ? x < 9 && y < 9 && x > 5 && y > 5 ? 1 : 4 : 0;
        });
    }

    public static Art sun() {
        return make(24, (x, y) -> {
            double dx = x - 11.5, dy = y - 11.5, r = Math.hypot(dx, dy);
            if (r < 5.6) return 6;
            double k = Math.atan2(dy, dx) / (Math.PI / 4);
            return r > 6.8 && r < 11.3 && Math.abs(k - Math.round(k)) * r < 1.5 ? 5 : 0;
        });
    }
}
