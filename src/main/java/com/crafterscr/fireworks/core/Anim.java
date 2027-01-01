package com.crafterscr.fireworks.core;

import java.util.ArrayList;
import java.util.List;

/** Animación de una explosión. Distancias en bloques, tiempo en ticks. */
public abstract class Anim {
    public interface Sink {
        /** x,y en el plano que mira al jugador; z = profundidad; drop = caída vertical; brillo 0..1+; core = punto blanco central. */
        void spark(float x, float y, float z, float drop, float size, int rgb, float bright, float core);
    }

    public float width, height, life;
    /** Espacio que ocupan los adornos alrededor de la figura. */
    public float margin;
    /** Momento en que la figura ya se ve completa. */
    public float settled;
    /** Chispas cuadradas al estilo Minecraft. */
    public boolean pixel;
    /** Momentos en que suenan los estallidos pequeños. */
    public final List<Float> pops = new ArrayList<>();

    /** Separación entre chispas, en bloques: sirve para saber si desde lejos se distinguen. */
    public float grain;
    /** Cuánto cuesta dibujarla, en chispas aproximadas. */
    public int weight;

    /**
     * @param skip dibuja una de cada skip chispas de la figura, más grandes para que cubran lo mismo (1 = todas)
     * @param skipExtra lo mismo para los adornos
     * @param trail 0 = sin estelas, 1 = la mitad, 2 = completas
     */
    public abstract void render(float age, Sink sink, int skip, int skipExtra, int trail);

    /** Con todo el detalle. */
    public final void render(float age, Sink sink) { render(age, sink, 1, 1, 2); }

    public static Anim of(Firework f, long seed) {
        return f instanceof Design d ? new Burst(d, seed) : new ShellBurst((Shell) f, seed);
    }
}
