package com.crafterscr.fireworks.client.render;

import com.crafterscr.fireworks.client.gui.Ui;
import com.crafterscr.fireworks.firework.Design;
import com.crafterscr.fireworks.firework.Firework;
import com.crafterscr.fireworks.firework.Ground;
import com.crafterscr.fireworks.firework.Shell;
import com.crafterscr.fireworks.firework.Show;
import com.crafterscr.fireworks.firework.animation.Anim;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import java.util.Random;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;

/** Cielo nocturno de las vistas previas. */
public final class Sky {
    private Sky() { }

    public static void background(GuiGraphics g, int x0, int y0, int x1, int y1, boolean day) {
        int w = Math.max(1, x1 - x0), h = Math.max(1, y1 - y0);
        if (day) g.fillGradient(x0, y0, x1, y1, 0xFF5B93DE, 0xFFB4D6F4);
        else g.fillGradient(x0, y0, x1, y1, 0xFF04050F, 0xFF1B1D45);
        Random r = new Random(42);
        for (int i = 0; i < (day ? 0 : 70); i++) {
            int sx = x0 + r.nextInt(w), sy = y0 + r.nextInt(Math.max(1, h * 3 / 4));
            int a = 60 + (int) (90 * (.5 + .5 * Math.sin(Util.getMillis() / 700.0 + i)));
            g.fill(sx, sy, sx + 1, sy + 1, a << 24 | 0xDDE4FF);
        }
        r.setSeed(9);
        for (int x = x0; x < x1; ) {
            int bw = 10 + r.nextInt(16), bh = 5 + r.nextInt(14);
            g.fill(x, y1 - bh, x + bw, y1, day ? 0xFF4B6A8C : 0xFF070914);
            for (int k = x + 3; k < x + bw - 3; k += 5) if (r.nextInt(3) == 0) g.fill(k, y1 - bh + 3, k + 2, y1 - bh + 5, day ? 0xFF6F8DAE : 0xFFB98A3A);
            x += bw;
        }
        g.flush();
    }

    /** u = avance de la subida, de 0 a 1. */
    public static void rocket(SparkBatch b, float fromX, float fromY, float toX, float toY, float u, float step) {
        b.pixel = false;
        for (int k = 0; k < 14; k++) {
            float v = u - k * step;
            if (v < 0) break;
            float e = 1 - (float) Math.pow(1 - v, 1.7);
            b.spark(fromX + (toX - fromX) * v + (float) Math.sin(v * 9 + k) * k * .09f, fromY + (toY - fromY) * e, 0, 7 - k * .35f,
                    k == 0 ? 0xFFFFFF : 0xFFC46A, 1 - k / 14f, k == 0 ? 1 : 0);
        }
    }

    public static void anim(SparkBatch b, Anim a, float age, float cx, float cy, float scale) {
        b.pixel = a.pixel;
        a.smoke(age, (x, y, z, size, rgb, alpha, look) -> b.puff(cx + x * scale, cy - y * scale, 0, size * scale, rgb, alpha, look), 1);
        a.render(age, (x, y, z, drop, size, rgb, bright, core) -> {
            // Las chispas más pequeñas que un píxel se dibujan de un píxel, pero más tenues
            float px = size * scale;
            if (px < 0) {
                b.spark(cx + x * scale, cy - (y - drop) * scale, 0, px, rgb, bright, 0);
                return;
            }
            b.spark(cx + x * scale, cy - (y - drop) * scale, 0, Math.max(1.1f, px), rgb, px < 1.1f ? bright * Math.max(.4f, px / 1.1f) : bright, core);
        });
    }

    /**
     * Dibuja un espectáculo completo a escala, visto desde el público.
     * now = ticks de ensayo, o negativo para mostrar solo el paso elegido ya abierto. Devuelve el tick en que termina.
     */
    public static float stage(GuiGraphics g, int x0, int y0, int w, int h, Show show, Map<Firework, Anim> cache, float now, int selected) {
        int x1 = x0 + w, y1 = y0 + h;
        Ui.box(g, x0 - 1, y0 - 1, w + 2, h + 2, 0xFF050714, Ui.LINE);
        g.enableScissor(x0, y0, x1, y1);
        if (cache.size() > 120) cache.clear();
        float ex = 30, ey = 40;
        for (Show.Step s : show.steps()) {
            Anim a = cache.computeIfAbsent(s.firework(), k -> Anim.of(k, k.hashCode()));
            ex = Math.max(ex, Math.max(Math.abs(s.offset(0)), Math.abs(s.offset(s.count() - 1))) + a.width * .55f + 3);
            ey = Math.max(ey, s.firework().altitude() + (s.firework() instanceof Ground ? a.height : a.height * .75f) + 4);
        }
        int smoky = 0;
        for (Show.Step s : show.steps()) if (cache.get(s.firework()) != null && cache.get(s.firework()).smoky) smoky++;
        // Si al menos la mitad es humo, el ensayo se ve de día
        background(g, x0, y0, x1, y1, smoky * 2 >= Math.max(1, show.steps().size()));
        float scale = Math.min(w / (ex * 2), (h - 6) / ey), cx = (x0 + x1) / 2f, ground = y1 - 4, end = 0;
        SparkBatch batch = new SparkBatch(g.pose().last().pose(), 1, 0, 0, 0, -1, 0);
        for (int i = 0; i < show.steps().size(); i++) {
            Show.Step s = show.steps().get(i);
            Firework f = s.firework();
            if (f.isBlank()) continue;
            Anim a = cache.computeIfAbsent(f, k -> Anim.of(k, k.hashCode()));
            float flight = f.rise();
            float t = now >= 0 ? now - show.launchTick(i) : i == selected ? flight + a.settled + 2 : -1;
            end = Math.max(end, show.launchTick(i) + flight + a.life);
            if (t < 0 || t > flight + a.life) continue;
            for (int k = 0; k < s.count(); k++) {
                float x = cx + s.offset(k) * scale, y = ground - f.altitude() * scale;
                if (t < flight) rocket(batch, cx, ground, x, y, t / flight, .018f);
                else anim(batch, a, t - flight, x, y, scale);
            }
        }
        finish(batch);
        g.disableScissor();
        return end;
    }

    /** Una sola figura ajustada al recuadro: los cohetes se abren en el centro y los de suelo salen de abajo. */
    public static void single(SparkBatch b, Firework f, Anim a, float age, float x, float y, float w, float h) {
        float cx = x + w / 2, cy = y + h * .46f, scale;
        switch (f) {
            case Design d -> {
                // El anillo y las chispas ocupan más espacio que el texto
                boolean wide = d.extra() == Design.RING || d.extra() == Design.SPARKS;
                scale = Math.min(w / (a.width * (wide ? 1.14f : 1f) + a.margin * (wide ? 3.6f : 2.4f)), h / (a.height * 1.1f + a.margin * (wide ? 4.2f : 3.2f)));
            }
            case Shell s -> scale = Math.min(w, h) / (a.height * 1.25f);
            case Ground g -> {
                cy = y + h - 5;
                scale = Math.min(w / (a.width * 1.15f + 2), (h - 8) / (a.height * 1.12f + 1));
            }
        }
        if (age >= 0) anim(b, a, age, cx, cy, scale);
        else rocket(b, cx, y + h, cx, cy, (age + 16) / 16, .028f);
    }

    public static void finish(SparkBatch b) {
        b.draw(false);
        RenderSystem.enableBlend();
    }
}
