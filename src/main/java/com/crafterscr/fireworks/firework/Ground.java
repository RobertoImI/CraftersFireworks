package com.crafterscr.fireworks.firework;

/**
 * Fuego artificial que se queda en el suelo: no sube, arde durante unos segundos donde se coloca.
 * En el confeti, crackle agrega serpentinas y pixel usa papelitos de muchos colores.
 */
public record Ground(int type, int color, int color2, int height, int width, int seconds, boolean crackle, boolean pixel) implements Firework {
    public static final int TYPES = 9;
    public static final int FOUNTAIN = 0, FLARE = 1, CASCADE = 2, WHEEL = 3, CANDLE = 4, MINE = 5, BATTERY = 6, SMOKE = 7, CONFETTI = 8;
    public static final int MIN_HEIGHT = 2, MAX_HEIGHT = 30, MIN_WIDTH = 1, MAX_WIDTH = 40, MIN_SECONDS = 2, MAX_SECONDS = 30;

    public Ground {
        type = Design.clamp(type, 0, TYPES - 1);
        color &= 0xFFFFFF;
        color2 &= 0xFFFFFF;
        height = Design.clamp(height, MIN_HEIGHT, MAX_HEIGHT);
        width = Design.clamp(width, MIN_WIDTH, MAX_WIDTH);
        seconds = Design.clamp(seconds, MIN_SECONDS, MAX_SECONDS);
    }

    @Override
    public String title() { return ""; }

    @Override
    public boolean isBlank() { return false; }

    /** Se enciende al instante, a nivel del suelo. */
    @Override
    public int altitude() { return 0; }

    @Override
    public boolean launched() { return false; }

    @Override
    public boolean smoke() { return type == SMOKE; }

    /** La mina es un solo disparo; los demás arden el tiempo elegido. */
    public boolean lasts() { return type != MINE; }

    /** Medidas que se ven bien para cada tipo. */
    public static Ground preset(int type) {
        return switch (type) {
            case FLARE -> new Ground(FLARE, 0xFF3B3B, 0xFFB0A0, 5, 5, 10, true, false);
            case CASCADE -> new Ground(CASCADE, 0xFFF3D0, 0xFFC24A, 12, 20, 10, true, false);
            case WHEEL -> new Ground(WHEEL, 0xFF4FD8, 0x5CF2FF, 9, 8, 10, false, false);
            case CANDLE -> new Ground(CANDLE, 0xFF5A4A, 0x4DFF9A, 18, 5, 8, true, false);
            case MINE -> new Ground(MINE, 0xFFD54A, 0xFF5A1F, 16, 8, 2, true, false);
            case BATTERY -> new Ground(BATTERY, 0x5CF2FF, 0xFF4FD8, 24, 30, 6, true, false);
            case SMOKE -> new Ground(SMOKE, 0xFF4FD8, 0x4AA3FF, 10, 5, 12, false, false);
            case CONFETTI -> new Ground(CONFETTI, 0xFF4FD8, 0xFFD54A, 14, 14, 3, true, true);
            default -> new Ground(FOUNTAIN, 0xFFD54A, 0xFFF3B0, 8, 7, 8, true, false);
        };
    }

    public Ground colors(int a, int b) { return new Ground(type, a, b, height, width, seconds, crackle, pixel); }
    public Ground size(int h, int w, int s) { return new Ground(type, color, color2, h, w, s, crackle, pixel); }
}
