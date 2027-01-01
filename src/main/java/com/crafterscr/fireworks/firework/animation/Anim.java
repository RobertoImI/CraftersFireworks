package com.crafterscr.fireworks.firework.animation;

import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import java.util.ArrayList;
import java.util.List;

/** Animación de una explosión. Distancias en bloques, tiempo en ticks. */
public abstract class Anim {
    public interface Sink {
        /** x,y en el plano que mira al jugador; z = profundidad; drop = caída vertical; brillo 0..1+; core = punto blanco central.
         *  size negativo = resplandor siempre redondo, aunque las chispas sean cuadradas. */
        void spark(float x, float y, float z, float drop, float size, int rgb, float bright, float core);
    }

    public interface Puff {
        /** Nube opaca de humo; look = cuál de los 4 dibujos usa. */
        void puff(float x, float y, float z, float size, int rgb, float alpha, int look);
    }

    public interface Paper {
        /** Papelito: spin = giro en radianes; flat = qué tan de frente se ve, de 0 (de canto) a 1. */
        void paper(float x, float y, float z, float size, int rgb, float alpha, float spin, float flat);
    }

    public float width, height, life;
    /** Cuánto baja respecto al punto de origen: los drones despegan desde el piso. */
    public float below;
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

    /** Humo de la animación; la mayoría no tiene. */
    public void smoke(float age, Puff sink, int skip) { }

    /** Papelitos de la animación; solo los tiene el confeti. */
    public void paper(float age, Paper sink, int skip) { }

    /** Tiene humo o papelitos, que tapan en vez de brillar: se aprecia mejor de día. */
    public boolean smoky;
    /** Hace un estruendo al abrirse. */
    public boolean thunder;
    /** Lleva abejas, que suenan con un chisporroteo suave. */
    public boolean bees;

    /** Con todo el detalle. */
    public final void render(float age, Sink sink) { render(age, sink, 1, 1, 2); }

    public static Anim of(Firework f, long seed) {
        return switch (f) {
            case Design d -> d.drones() ? new DroneShow(d, seed) : d.smoke() ? new SmokeSign(d, seed) : new Burst(d, seed);
            case Shell s -> new ShellBurst(s, seed);
            case Ground g -> g.type() == Ground.CONFETTI ? new Confetti(g) : new GroundAnim(g);
        };
    }
}
