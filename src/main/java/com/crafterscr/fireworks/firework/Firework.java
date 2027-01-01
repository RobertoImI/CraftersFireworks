package com.crafterscr.fireworks.firework;

/** Un fuego artificial: de texto o dibujo (Design), normal (Shell) o desde el suelo (Ground). */
public sealed interface Firework permits Design, Shell, Ground {
    String title();
    boolean isBlank();
    /** Altura de la explosión o, en los de suelo, lo que alcanzan las chispas. */
    int height();

    /** Altura desde la que se dibuja la animación. */
    default int altitude() { return height(); }

    /** Ticks que tarda en subir antes de abrirse. */
    default float rise() { return 16 + height() * .5f; }
}
