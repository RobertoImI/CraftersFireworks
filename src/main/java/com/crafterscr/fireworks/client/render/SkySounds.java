package com.crafterscr.fireworks.client.render;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Mezcla de los sonidos del cielo, para que un espectáculo envuelva sin saturarse.
 * Cada explosión suena desde su lugar, de lejos usa la versión grave y retumbante del juego, y deja un eco a los lados del jugador.
 * Varias iguales a la vez salen escalonadas, como una ráfaga, en vez de sumarse en un solo golpe.
 */
public final class SkySounds {
    /**
     * far = versión para cuando está lejos; loud = volumen de cerca, de 0 a 1; reach = bloques hasta los que se oye;
     * voices = cuántos pueden sonar en cada lapso de window ticks; echo = fuerza del eco.
     */
    private record Kind(SoundEvent near, SoundEvent far, float loud, float reach, float pitch, int voices, int window, float echo) {
        Kind(SoundEvent sound, float loud, float reach, float pitch, int voices, int window) { this(sound, sound, loud, reach, pitch, voices, window, 0); }
    }

    static final Kind BIG = new Kind(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, 1F, 420, 1F, 5, 8, .34F);
    static final Kind SOFT = new Kind(SoundEvents.FIREWORK_ROCKET_BLAST, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, .9F, 380, 1F, 4, 8, .26F);
    static final Kind POP = new Kind(SoundEvents.FIREWORK_ROCKET_BLAST, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, .45F, 200, 1.25F, 3, 4, 0);
    static final Kind TWINKLE = new Kind(SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, .7F, 320, 1F, 3, 10, 0);
    static final Kind LAUNCH = new Kind(SoundEvents.FIREWORK_ROCKET_LAUNCH, .6F, 130, 1F, 3, 6);
    static final Kind IGNITE = new Kind(SoundEvents.FIREWORK_ROCKET_LAUNCH, .45F, 110, .7F, 2, 8);
    static final Kind MINE = new Kind(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST_FAR, .9F, 240, .75F, 4, 8, .25F);
    static final Kind CONFETTI = new Kind(SoundEvents.FIREWORK_ROCKET_BLAST, .6F, 130, .8F, 3, 8);
    static final Kind PUFF = new Kind(SoundEvents.FIREWORK_ROCKET_BLAST, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, .6F, 260, .65F, 3, 8, .2F);
    static final Kind HISS = new Kind(SoundEvents.FIRE_EXTINGUISH, .25F, 100, .7F, 1, 10);
    static final Kind THUNDER = new Kind(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1F, 480, .5F, 3, 8);
    static final Kind CRACK = new Kind(SoundEvents.LIGHTNING_BOLT_IMPACT, .7F, 380, .8F, 2, 8);
    /** Retumbo largo que queda rodando después del trueno. */
    static final Kind RUMBLE = new Kind(SoundEvents.LIGHTNING_BOLT_THUNDER, .4F, 480, .8F, 1, 60);
    /** Un chisporroteo fino y lejano. El zumbido de abeja del juego cansaba incluso a poco volumen. */
    static final Kind BEES = new Kind(SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, .3F, 220, 1.35F, 1, 50);
    static final Kind FIRE = new Kind(SoundEvents.FIRE_AMBIENT, .5F, 60, 1.4F, 1, 6);
    static final Kind CRACKLE = new Kind(SoundEvents.FIREWORK_ROCKET_TWINKLE, .28F, 80, 1.1F, 1, 12);

    /** Distancia desde la que se usa la versión lejana. */
    private static final double FAR = 24;
    /** Volumen de cada uno cuando varios salen juntos. */
    private static final float[] EXTRA = {1, .8F, .65F, .5F, .4F};
    private static final Map<Kind, int[]> RECENT = new HashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static int clock;
    /** Cuánto está sonando ahora mismo; se apaga solo. */
    private static float busy;

    private SkySounds() { }

    static void tick() {
        clock++;
        busy *= .85F;
    }

    static boolean every(int ticks) { return clock % ticks == 0; }

    static void play(Kind k, Vec3 at) { play(k, at, 0); }

    /** size = tamaño de la explosión, de 0 a 1: las grandes suenan más graves y dejan más eco. */
    static void play(Kind k, Vec3 at, float size) {
        Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double far = at.distanceTo(ear);
        float gain = k.loud * (float) (1 - far / k.reach);
        if (gain < .01F) return;
        int[] last = RECENT.computeIfAbsent(k, x -> new int[]{clock - 1000, 0}); // inicio del lapso, cuántos van
        if (clock - last[0] >= k.window) { last[0] = clock; last[1] = 0; }
        if (last[1] >= k.voices) return;
        int n = last[1]++;
        gain *= EXTRA[n] / (1 + busy * .16F);
        busy += gain;
        float pitch = k.pitch * (1 - size * .28F) * (.93F + RANDOM.nextFloat() * .14F);
        // El sonido tarda un poco en llegar, y los que salen juntos llegan uno tras otro
        int delay = (int) Math.min(16, far * .2) + n * 2;
        emit(far < FAR ? k.near : k.far, at, gain, pitch, delay);
        if (k.echo > 0 && n == 0) {
            // El eco rebota a un lado y luego al otro del jugador, cada vez más grave y suave
            float echo = gain * k.echo * (1 + size * .6F);
            Vec3 d = at.subtract(ear);
            double flat = Math.max(1, Math.sqrt(d.x * d.x + d.z * d.z)), sx = -d.z / flat * 22, sz = d.x / flat * 22;
            int side = RANDOM.nextFloat() < .5F ? -1 : 1;
            emit(k.far, new Vec3(ear.x + sx * side, ear.y + 6, ear.z + sz * side), echo, pitch * .85F, delay + 7);
            emit(k.far, new Vec3(ear.x - sx * side, ear.y + 6, ear.z - sz * side), echo * .65F, pitch * .75F, delay + 14);
        }
    }

    private static void emit(SoundEvent sound, Vec3 at, float gain, float pitch, int delay) {
        SoundInstance s = new SimpleSoundInstance(sound.getLocation(), SoundSource.AMBIENT, gain, Math.max(.5F, pitch), RANDOM, false, 0, SoundInstance.Attenuation.NONE, at.x, at.y, at.z, false);
        if (delay > 0) Minecraft.getInstance().getSoundManager().playDelayed(s, delay);
        else Minecraft.getInstance().getSoundManager().play(s);
    }
}
