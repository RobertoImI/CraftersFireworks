package com.crafterscr.fireworks.core;

/** Un fuego artificial: de texto (Design) o normal (Shell). */
public sealed interface Firework permits Design, Shell {
    String title();
    boolean isBlank();
    /** Altura de la explosión, en bloques. */
    int height();

    /** Ticks que tarda en subir. */
    static float flight(int height) { return 16 + height * .5f; }
}
