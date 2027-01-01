package com.crafterscr.fireworks.client.render;

import com.crafterscr.fireworks.Config;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.animation.Anim;
import com.crafterscr.fireworks.util.VanillaFireworks;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Explosiones de texto activas en el mundo. */
public final class SkyRenderer {
    private static final int MAX_ACTIVE = 48;
    private static final List<Active> ACTIVE = new ArrayList<>();
    /** Animaciones recientes: varios cohetes iguales comparten una, y así no hay tirones al explotar juntos. */
    private static final Map<Firework, CompletableFuture<Anim>> RECENT = new LinkedHashMap<>(32, .75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Firework, CompletableFuture<Anim>> eldest) { return size() > 24; }
    };
    private static ClientLevel level;

    private static final class Active {
        Anim burst;
        boolean twinkle, ground, crackle;
        Vec3 pos, right, up, look;
        int age, nextPop;
    }

    private SkyRenderer() { }

    /** Calcula la animación en segundo plano. Se llama cuando sale el cohete. */
    public static void prepare(Firework fw) {
        if (fw.isBlank() || fw instanceof Shell s && s.vanilla()) return;
        CreeperFace.load();
        RECENT.computeIfAbsent(fw, k -> CompletableFuture.supplyAsync(() -> Anim.of(k, k.hashCode()), Util.backgroundExecutor()));
    }

    private static Anim animation(Firework fw) {
        prepare(fw);
        return RECENT.get(fw).join();
    }

    public static void explode(Firework fw, double x, double y, double z, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || fw.isBlank()) return;
        if (fw instanceof Shell s && s.vanilla()) {
            // Tamaño original: la explosión auténtica de Minecraft, con sus propios sonidos
            mc.level.createFireworks(x, y, z, 0, 0, 0, VanillaFireworks.toFireworks(s).explosions());
            return;
        }
        if (mc.level != level) { ACTIVE.clear(); level = mc.level; }
        Active a = new Active();
        a.burst = animation(fw);
        boolean face = switch (fw) {
            case Design d -> d.faceViewer();
            case Shell s -> true;
            // De pie y mirando al público, para que las cascadas vecinas queden alineadas
            case Ground g -> false;
        };
        a.twinkle = fw instanceof Design d ? d.twinkle() : fw instanceof Shell s && s.stars().stream().anyMatch(Shell.Star::twinkle);
        a.ground = fw instanceof Ground;
        a.crackle = fw instanceof Ground g && g.crackle();
        a.pos = new Vec3(x, y, z);
        Vec3 look = a.pos.subtract(mc.gameRenderer.getMainCamera().getPosition());
        boolean vertical = look.x * look.x + look.z * look.z < 1;
        if (!face || vertical) {
            double r = Math.toRadians(face ? mc.gameRenderer.getMainCamera().getYRot() : yaw);
            look = new Vec3(-Math.sin(r), 0, Math.cos(r));
        }
        a.look = look.normalize();
        a.right = new Vec3(-a.look.z, 0, a.look.x).normalize();
        a.up = a.right.cross(a.look);
        if (ACTIVE.size() >= MAX_ACTIVE) ACTIVE.remove(0);
        ACTIVE.add(a);
        if (fw instanceof Ground g) {
            switch (g.type()) {
                case Ground.MINE -> sound(a, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 8F, .7F);
                case Ground.SMOKE -> sound(a, SoundEvents.FIRE_EXTINGUISH, 1F, .8F);
                default -> sound(a, SoundEvents.FIREWORK_ROCKET_LAUNCH, 3F, .7F);
            }
        } else if (a.burst.thunder) {
            sound(a, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 24F, .5F);
            sound(a, SoundEvents.LIGHTNING_BOLT_IMPACT, 16F, .8F);
        }
        else sound(a, !(fw instanceof Design d3) || d3.reveal() == Design.BURST ? SoundEvents.FIREWORK_ROCKET_LARGE_BLAST : SoundEvents.FIREWORK_ROCKET_BLAST, 20F, 1F);
    }

    private static void sound(Active a, SoundEvent s, float volume, float pitch) {
        level.playLocalSound(a.pos.x, a.pos.y, a.pos.z, s, SoundSource.AMBIENT, volume, pitch, true);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) { ACTIVE.clear(); level = mc.level; }
        if (level == null || mc.isPaused()) return;
        for (Active a : ACTIVE) {
            a.age++;
            boolean pop = false;
            while (a.nextPop < a.burst.pops.size() && a.burst.pops.get(a.nextPop) <= a.age) { pop |= a.burst.pops.get(a.nextPop) > 0; a.nextPop++; }
            if (a.ground && !a.burst.smoky && a.age < a.burst.life - 30) {
                if (a.age % 14 == 0) sound(a, SoundEvents.FIRE_AMBIENT, 2F, 1.4F + level.random.nextFloat() * .4F);
                if (a.crackle && a.age % 40 == 20) sound(a, SoundEvents.FIREWORK_ROCKET_TWINKLE, 3F, 1.1F);
            }
            if (pop) sound(a, SoundEvents.FIREWORK_ROCKET_BLAST, a.ground ? 4F : 8F, 1.15F + level.random.nextFloat() * .35F);
            if (a.age == 20 && a.twinkle) sound(a, SoundEvents.FIREWORK_ROCKET_TWINKLE, 20F, 1F);
        }
        ACTIVE.removeIf(a -> a.age > a.burst.life);
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        Vector3f left = event.getCamera().getLeftVector(), up = event.getCamera().getUpVector();
        Config.Quality quality = Config.QUALITY.get();
        // Con demasiadas explosiones a la vez se aligeran los adornos, nunca el texto ni los dibujos
        int load = 0;
        for (Active a : ACTIVE) load += a.burst.weight;
        int crowd = Math.min(3, 1 + load / quality.budget);
        int trail = quality == Config.Quality.LOW ? 0 : quality == Config.Quality.MEDIUM || crowd > 1 ? 1 : 2;
        int extra = Math.max(crowd, quality == Config.Quality.LOW ? 2 : 1);
        float zoom = event.getProjectionMatrix().m11() * Minecraft.getInstance().getWindow().getHeight() / 2F;
        SparkBatch batch = new SparkBatch(new Matrix4f(), -left.x(), -left.y(), -left.z(), up.x(), up.y(), up.z());
        // De noche el humo se oscurece, porque no tiene luz propia
        batch.light = Math.max(.3F, level.getSkyDarken(partial));
        for (Active a : ACTIVE) {
            double reach = (a.burst.width + a.burst.height + a.burst.margin * 4) * 1.5 + 70;
            if (!event.getFrustum().isVisible(AABB.ofSize(a.pos, reach, reach, reach))) continue;
            // Tamaño de una chispa en la pantalla: si no llega a un píxel, se juntan varias en una
            double pixels = a.burst.grain * zoom / Math.max(1, a.pos.distanceTo(cam));
            int far = pixels >= quality.minPixels ? 1 : pixels >= quality.minPixels * .6 ? 2 : 3;
            batch.pixel = a.burst.pixel;
            float cx = (float) (a.pos.x - cam.x), cy = (float) (a.pos.y - cam.y), cz = (float) (a.pos.z - cam.z);
            float rx = (float) a.right.x, rz = (float) a.right.z, ux = (float) a.up.x, uy = (float) a.up.y, uz = (float) a.up.z;
            float lx = (float) a.look.x, ly = (float) a.look.y, lz = (float) a.look.z;
            a.burst.smoke(a.age + partial, (x, y, z, size, rgb, alpha, look) ->
                    batch.puff(cx + rx * x + ux * y + lx * z, cy + uy * y + ly * z, cz + rz * x + uz * y + lz * z, size, rgb, alpha, look), Math.max(far, quality == Config.Quality.LOW ? 2 : 1));
            a.burst.render(a.age + partial, (x, y, z, drop, size, rgb, bright, core) ->
                    batch.spark(cx + rx * x + ux * y + lx * z, cy + uy * y + ly * z - drop, cz + rz * x + uz * y + lz * z, size, rgb, bright, core), far, Math.max(far, extra), trail);
        }
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        batch.draw(true);
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
