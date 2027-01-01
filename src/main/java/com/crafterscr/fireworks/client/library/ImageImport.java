package com.crafterscr.fireworks.client.library;

import com.crafterscr.fireworks.firework.Art;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Convierte una imagen PNG en un dibujo de la cuadrícula. */
public final class ImageImport {
    private ImageImport() { }

    public static Art read(Path file, int n) throws IOException {
        if (Files.size(file) > 8_000_000) throw new IOException("imagen demasiado grande");
        try (var in = Files.newInputStream(file); NativeImage img = NativeImage.read(in)) {
            int w = img.getWidth(), h = img.getHeight(), side = Math.max(w, h);
            // Si las cuatro esquinas tienen el mismo color, ese color es el fondo
            int bg = img.getPixelRGBA(0, 0);
            boolean solid = (bg >>> 24) > 128 && near(bg, img.getPixelRGBA(w - 1, 0)) && near(bg, img.getPixelRGBA(0, h - 1)) && near(bg, img.getPixelRGBA(w - 1, h - 1));
            return Art.make(n, (cx, cy) -> {
                long r = 0, g = 0, b = 0;
                int hit = 0, all = 0;
                // Hasta 8 x 8 muestras por celda
                for (int j = 0; j < 8; j++)
                    for (int i = 0; i < 8; i++) {
                        int x = (int) Math.floor((cx + (i + .5) / 8) * side / n - (side - w) / 2.0), y = (int) Math.floor((cy + (j + .5) / 8) * side / n - (side - h) / 2.0);
                        all++;
                        if (x < 0 || y < 0 || x >= w || y >= h) continue;
                        int c = img.getPixelRGBA(x, y); // orden ABGR
                        if ((c >>> 24) < 128 || solid && near(bg, c)) continue;
                        r += c & 255; g += c >> 8 & 255; b += c >> 16 & 255;
                        hit++;
                    }
                if (hit * 2 < all) return 0;
                return Art.nearest((int) (r / hit) << 16 | (int) (g / hit) << 8 | (int) (b / hit));
            });
        }
    }

    private static boolean near(int a, int b) {
        return Math.abs((a & 255) - (b & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a >> 16 & 255) - (b >> 16 & 255)) < 60 && (b >>> 24) > 128;
    }
}
