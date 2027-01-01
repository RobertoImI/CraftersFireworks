package com.crafterscr.fireworks.core;

import java.io.*;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/** Letras guardadas como campos de distancia: permiten cambiar el grosor y trazar contornos suaves. */
public final class FireworkFont {
    private static final String[] FILES = {"redonda", "bloque", "pixel", "elegante", "cubica", "cubica_gruesa", "cubica_alta", "mini", "gotica"};
    private static final FireworkFont[] CACHE = new FireworkFont[FILES.length];

    public static final class Glyph {
        float adv; int x, y, w, h; byte[] sd;
        /** Distancia al borde (positiva = dentro), en unidades de altura de mayúscula. */
        float dist(float px, float py) {
            float gx = px - x - .5f, gy = py - y - .5f;
            int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
            if (ix < 0 || iy < 0 || ix >= w - 1 || iy >= h - 1) return -1f;
            float fx = gx - ix, fy = gy - iy;
            int i = iy * w + ix;
            float a = sd[i] + (sd[i + 1] - sd[i]) * fx, b = sd[i + w] + (sd[i + w + 1] - sd[i + w]) * fx;
            return (a + (b - a) * fy) / 12f;
        }
    }

    final float cap;
    /** Tamaño de un píxel de la letra, o 0 si es una letra de trazo suave. */
    final float px;
    private final Map<Integer, Glyph> glyphs = new HashMap<>();

    private FireworkFont(DataInputStream in) throws IOException {
        cap = in.readInt();
        px = in.readFloat();
        int n = in.readInt();
        for (int i = 0; i < n; i++) {
            int cp = in.readInt();
            Glyph g = new Glyph();
            g.adv = in.readFloat();
            g.x = in.readShort(); g.y = in.readShort(); g.w = in.readShort(); g.h = in.readShort();
            g.sd = new byte[g.w * g.h];
            in.readFully(g.sd);
            glyphs.put(cp, g);
        }
    }

    Glyph glyph(int cp) {
        Glyph g = glyphs.get(cp);
        return g != null ? g : glyphs.get(cp == 160 ? 32 : (int) '?');
    }

    public boolean has(int cp) { return glyphs.containsKey(cp); }

    public static synchronized FireworkFont get(int i) {
        if (CACHE[i] == null) {
            try (InputStream raw = FireworkFont.class.getResourceAsStream("/fireworkfonts/" + FILES[i] + ".bin")) {
                if (raw == null) throw new FileNotFoundException(FILES[i]);
                CACHE[i] = new FireworkFont(new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw))));
            } catch (IOException e) {
                throw new UncheckedIOException("No se pudo leer la fuente " + FILES[i], e);
            }
        }
        return CACHE[i];
    }
}
