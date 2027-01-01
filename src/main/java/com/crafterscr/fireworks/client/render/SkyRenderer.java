package com.crafterscr.fireworks.client.render;

import com.crafterscr.fireworks.Config;
import com.crafterscr.fireworks.client.compat.Shaders;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.animation.Anim;
import com.crafterscr.fireworks.firework.animation.DroneShow;
import com.crafterscr.fireworks.firework.animation.SmokeTrail;
import com.crafterscr.fireworks.network.ExplodePayload.Link;
import com.crafterscr.fireworks.util.VanillaFireworks;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Explosiones de texto activas en el mundo. */
public final class SkyRenderer {
    private static final int MAX_ACTIVE = 48;
    private static final List<Active> ACTIVE = new ArrayList<>();
    /** Animaciones recientes: varios cohetes iguales comparten una, y así no hay tirones al explotar juntos. */
    private static final Map<Firework, CompletableFuture<Anim>> RECENT = new LinkedHashMap<>(32, .75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Firework, CompletableFuture<Anim>> eldest) { return size() > 24; }
    };
    /** Grupo de la prueba que se lanza desde el diseñador. */
    private static final int TEST = -1;
    /** Distancia a la que un cohete de drones se une a los que ya están volando. */
    private static final double JOIN = 48;
    /** Drones cuyas figuras todavía se están calculando. Salen en orden en cuanto estén listas. */
    private static final Deque<Waiting> WAITING = new ArrayDeque<>();
    private static ClientLevel level;

    private record Waiting(Design design, CompletableFuture<Anim> figures, Vec3 pos, float yaw, Link link) { }

    private static final class Active {
        Anim burst;
        boolean twinkle, ground, crackle;
        Vec3 pos, right, up, look;
        int age, nextPop, group;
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

    /** Silbido de un cohete al salir. */
    public static void whistle(Vec3 from) { SkySounds.play(SkySounds.LAUNCH, from); }

    /** Estela de un cohete de humo, desde que sale. */
    public static void trail(Firework fw, Vec3 from, float yaw, float forward, float side) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != level) enter(mc.level);
        Active a = new Active();
        a.burst = new SmokeTrail(fw, forward, side);
        a.pos = from;
        aim(a, direction(yaw));
        add(a);
    }

    /** Prueba desde el diseñador: reemplaza a la anterior. */
    public static void test(Firework fw, double x, double y, double z, float yaw) {
        ACTIVE.removeIf(a -> a.group == TEST);
        explode(fw, x, y, z, yaw, new Link(TEST, 0));
    }

    /** Si ya hay drones volando siguen ellos con la nueva figura; si no, despega un grupo. */
    private static void drones(Waiting w) {
        DroneShow show = ((DroneShow) w.figures.join()).copy();
        for (Active a : ACTIVE) {
            if (!(a.burst instanceof DroneShow flying) || a.group != w.link.group()) continue;
            Vec3 d = w.pos.subtract(a.pos);
            if (a.group == 0 && (d.x * d.x + d.z * d.z > JOIN * JOIN || flying.waiting(a.age) > 30)) continue;
            flying.join(show, a.age, (float) (d.x * a.right.x + d.z * a.right.z), (float) d.y, (float) (d.x * a.look.x + d.z * a.look.z), w.link.stay());
            return;
        }
        if (w.link.stay() > 0) show.hover(w.link.stay());
        open(w.design, show, w.pos, w.yaw).group = w.link.group();
    }

    public static void explode(Firework fw, double x, double y, double z, float yaw, Link link) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || fw.isBlank()) return;
        if (fw instanceof Shell s && s.vanilla()) {
            // Tamaño original: la explosión auténtica de Minecraft, con sus propios sonidos
            mc.level.createFireworks(x, y, z, 0, 0, 0, VanillaFireworks.toFireworks(s).explosions());
            return;
        }
        if (mc.level != level) enter(mc.level);
        Vec3 pos = new Vec3(x, y, z);
        if (fw instanceof Design d && d.drones()) {
            // No se espera el cálculo aquí: congelaría un instante el juego
            prepare(fw);
            WAITING.add(new Waiting(d, RECENT.get(fw), pos, yaw, link));
            return;
        }
        open(fw, animation(fw), pos, yaw).group = link.group();
    }

    private static void enter(ClientLevel next) {
        ACTIVE.clear();
        WAITING.clear();
        level = next;
    }

    private static Active open(Firework fw, Anim burst, Vec3 pos, float yaw) {
        Minecraft mc = Minecraft.getInstance();
        Active a = new Active();
        a.burst = burst;
        boolean face = switch (fw) {
            case Design d -> d.faceViewer();
            case Shell s -> true;
            // De pie y mirando al público, para que las cascadas vecinas queden alineadas
            case Ground g -> false;
        };
        a.twinkle = fw instanceof Design d ? d.twinkle() && d.style() == Design.FIRE : fw instanceof Shell s && s.stars().stream().anyMatch(Shell.Star::twinkle);
        a.ground = fw instanceof Ground;
        a.crackle = fw instanceof Ground g && g.crackle();
        a.pos = pos;
        Vec3 look = a.pos.subtract(mc.gameRenderer.getMainCamera().getPosition());
        boolean vertical = look.x * look.x + look.z * look.z < 1;
        if (!face || vertical) {
            look = direction(face ? mc.gameRenderer.getMainCamera().getYRot() : yaw);
        }
        aim(a, look);
        add(a);
        if (fw instanceof Ground g) {
            switch (g.type()) {
                case Ground.MINE -> SkySounds.play(SkySounds.MINE, pos);
                case Ground.CONFETTI -> SkySounds.play(SkySounds.CONFETTI, pos);
                case Ground.SMOKE -> SkySounds.play(SkySounds.HISS, pos);
                default -> SkySounds.play(SkySounds.IGNITE, pos);
            }
        } else if (fw instanceof Design d && d.style() != Design.FIRE) {
            // Los drones van en silencio; el humo solo sisea, con un golpe sordo si llegó en cohete
            if (d.smoke()) SkySounds.play(SkySounds.HISS, pos);
            if (d.smoke() && d.launched()) SkySounds.play(SkySounds.PUFF, pos);
        } else if (a.burst.thunder) {
            SkySounds.play(SkySounds.THUNDER, pos);
            SkySounds.play(SkySounds.CRACK, pos);
            SkySounds.play(SkySounds.RUMBLE, pos);
        } else if (a.burst.bees) {
            SkySounds.play(SkySounds.SOFT, pos);
            SkySounds.play(SkySounds.BEES, pos);
        }
        else SkySounds.play(!(fw instanceof Design d3) || d3.reveal() == Design.BURST ? SkySounds.BIG : SkySounds.SOFT, pos, Math.min(1, (a.burst.width + a.burst.height) / 110));
        return a;
    }

    private static Vec3 direction(float yaw) {
        double r = Math.toRadians(yaw);
        return new Vec3(-Math.sin(r), 0, Math.cos(r));
    }

    private static void aim(Active a, Vec3 look) {
        a.look = look.normalize();
        a.right = new Vec3(-a.look.z, 0, a.look.x).normalize();
        a.up = a.right.cross(a.look);
    }

    private static void add(Active a) {
        if (ACTIVE.size() >= MAX_ACTIVE) {
            // Sale la más antigua, pero no los drones, que duran todo el espectáculo
            int old = 0;
            while (old < ACTIVE.size() - 1 && ACTIVE.get(old).burst instanceof DroneShow) old++;
            ACTIVE.remove(old);
        }
        ACTIVE.add(a);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) enter(mc.level);
        if (level == null || mc.isPaused()) return;
        while (!WAITING.isEmpty() && WAITING.peek().figures.isDone()) drones(WAITING.poll());
        SkySounds.tick();
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        List<Active> fires = new ArrayList<>();
        for (Active a : ACTIVE) {
            a.age++;
            boolean pop = false;
            while (a.nextPop < a.burst.pops.size() && a.burst.pops.get(a.nextPop) <= a.age) { pop |= a.burst.pops.get(a.nextPop) > 0; a.nextPop++; }
            if (a.ground && !a.burst.smoky && a.age < a.burst.life - 30) {
                fires.add(a);
            }
            if (pop) SkySounds.play(SkySounds.POP, a.pos);
            if (a.age == 20 && a.twinkle) SkySounds.play(SkySounds.TWINKLE, a.pos);
        }
        // Los de suelo se turnan: el fuego se oye venir de un lado y de otro, sin sumar un ruido por cada uno
        if (!fires.isEmpty() && SkySounds.every(fires.size() > 2 ? 9 : 14)) {
            fires.removeIf(a -> a.pos.distanceToSqr(cam) > 70 * 70);
            if (!fires.isEmpty()) {
                Active a = fires.get(level.random.nextInt(fires.size()));
                SkySounds.play(SkySounds.FIRE, a.pos);
                if (a.crackle && level.random.nextInt(3) == 0) SkySounds.play(SkySounds.CRACKLE, a.pos);
            }
        }
        ACTIVE.removeIf(a -> a.age > a.burst.life);
    }

    public static void render(RenderLevelStageEvent event) {
        if (ACTIVE.isEmpty()) return;
        boolean particles = event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES;
        if (!particles && event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        // Un shader trataría las chispas como objetos del mundo: bordes negros y otros colores. Por eso, si hay uno, se dibujan cuando ya terminó
        boolean shaders = Shaders.active();
        if (particles == shaders) return;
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
            double reach = (a.burst.width + a.burst.height + a.burst.margin * 4) * 1.5 + 70 + a.burst.below * 2;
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
            a.burst.paper(a.age + partial, (x, y, z, size, rgb, alpha, spin, flat) ->
                    batch.paper(cx + rx * x + ux * y + lx * z, cy + uy * y + ly * z, cz + rz * x + uz * y + lz * z, size, rgb, alpha, spin, flat), Math.max(far, quality == Config.Quality.LOW ? 2 : 1));
            a.burst.render(a.age + partial, (x, y, z, drop, size, rgb, bright, core) ->
                    batch.spark(cx + rx * x + ux * y + lx * z, cy + uy * y + ly * z - drop, cz + rz * x + uz * y + lz * z, size, rgb, bright, core), far, Math.max(far, extra), trail);
        }
        if (shaders) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            // El shader pudo dejar otra configuración
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.backupProjectionMatrix();
            RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        }
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        stack.mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        batch.draw(true);
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        if (shaders) RenderSystem.restoreProjectionMatrix();
    }
}
