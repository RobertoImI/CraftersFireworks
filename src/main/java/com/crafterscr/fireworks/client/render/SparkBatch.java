package com.crafterscr.fireworks.client.render;

import com.crafterscr.fireworks.CraftersFireworks;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Dibuja chispas brillantes sumando luz. Lo comparten la vista previa y el cielo. */
public final class SparkBatch {
    private static final ResourceLocation GLOW = CraftersFireworks.id("textures/effect/spark.png");
    private final Matrix4f matrix;
    private final BufferBuilder buffer;
    private static final ResourceLocation SMOKE = CraftersFireworks.id("textures/effect/smoke.png");
    /** Punto liso y claro de la textura de humo. */
    private static final float PLAIN_U = 7.5f / 64, PLAIN_V = 7.5f / 16;
    private final List<float[]> puffs = new ArrayList<>();
    /** Luz que recibe el humo, de 0 a 1. */
    public float light = 1;
    /** Chispas cuadradas en lugar de redondas. */
    public boolean pixel;
    private final float lx, ly, lz, ux, uy, uz;

    /** l = eje horizontal, u = eje vertical de cada chispa. */
    public SparkBatch(Matrix4f matrix, float lx, float ly, float lz, float ux, float uy, float uz) {
        this.matrix = matrix;
        this.lx = lx; this.ly = ly; this.lz = lz;
        this.ux = ux; this.uy = uy; this.uz = uz;
        buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    public void spark(float x, float y, float z, float size, int rgb, float bright, float core) {
        if (size < 0) {
            boolean square = pixel;
            pixel = false;
            quad(x, y, z, -size * .625f, rgb, bright);
            pixel = square;
            return;
        }
        quad(x, y, z, size * .625f, rgb, bright);
        if (core > 0) quad(x, y, z, size * .31f, 0xFFFFFF, bright * core);
    }

    /** El humo se guarda y se dibuja al final, de lo más lejano a lo más cercano. */
    public void puff(float x, float y, float z, float size, int rgb, float alpha, int look) {
        if (alpha > .1f) puffs.add(new float[]{x, y, z, size * .5f, rgb, alpha, look});
    }

    /** Papelito de color liso; se ordena y se dibuja junto con el humo. */
    public void paper(float x, float y, float z, float size, int rgb, float alpha, float spin, float flat) {
        if (alpha > .1f) puffs.add(new float[]{x, y, z, size * .5f, rgb, alpha, -1, spin, flat});
    }

    private void drawSmoke(boolean depthTest) {
        if (puffs.isEmpty()) return;
        if (depthTest) puffs.sort(Comparator.comparingDouble(p -> -(p[0] * p[0] + p[1] * p[1] + p[2] * p[2])));
        BufferBuilder smoke = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (float[] p : puffs) {
            boolean paper = p[6] < 0;
            // Un papelito refleja más luz que el humo, y cambia de tono al girar
            float lit = paper ? Math.max(light, .6f) * (.72f + .28f * p[8]) : light;
            int rgb = (int) p[4], cr = (int) ((rgb >> 16 & 255) * lit), cg = (int) ((rgb >> 8 & 255) * lit), cb = (int) ((rgb & 255) * lit), a = Math.min(255, (int) (p[5] * 255));
            float u = p[6] * .25f, v = u + .25f, r = p[3], ax = lx * r, ay = ly * r, az = lz * r, bx = ux * r, by = uy * r, bz = uz * r;
            float v0 = 0, v1 = 1;
            if (paper) {
                // Girado y aplastado; toma un solo punto liso del centro de la textura
                float c = (float) Math.cos(p[7]) * r, s = (float) Math.sin(p[7]) * r, f = .15f + .85f * p[8];
                ax = lx * c + ux * s; ay = ly * c + uy * s; az = lz * c + uz * s;
                bx = (ux * c - lx * s) * f; by = (uy * c - ly * s) * f; bz = (uz * c - lz * s) * f;
                u = v = PLAIN_U;
                v0 = v1 = PLAIN_V;
            }
            smoke.addVertex(matrix, p[0] - ax - bx, p[1] - ay - by, p[2] - az - bz).setUv(u, v1).setColor(cr, cg, cb, a);
            smoke.addVertex(matrix, p[0] + ax - bx, p[1] + ay - by, p[2] + az - bz).setUv(v, v1).setColor(cr, cg, cb, a);
            smoke.addVertex(matrix, p[0] + ax + bx, p[1] + ay + by, p[2] + az + bz).setUv(v, v0).setColor(cr, cg, cb, a);
            smoke.addVertex(matrix, p[0] - ax + bx, p[1] - ay + by, p[2] - az + bz).setUv(u, v0).setColor(cr, cg, cb, a);
        }
        upload(smoke.build(), SMOKE, false, depthTest);
    }

    private void quad(float x, float y, float z, float r, int rgb, float bright) {
        // El brillo va en el color y no en la transparencia: Minecraft recorta lo muy transparente y dejaba un borde marcado
        float k = Math.min(1, bright);
        if (k < .012f) return;
        int a = 255, cr = (int) ((rgb >> 16 & 255) * k), cg = (int) ((rgb >> 8 & 255) * k), cb = (int) ((rgb & 255) * k);
        float u0 = pixel ? .5f : 0, u1 = u0 + .5f;
        float ax = lx * r, ay = ly * r, az = lz * r, bx = ux * r, by = uy * r, bz = uz * r;
        buffer.addVertex(matrix, x - ax - bx, y - ay - by, z - az - bz).setUv(u0, 1).setColor(cr, cg, cb, a);
        buffer.addVertex(matrix, x + ax - bx, y + ay - by, z + az - bz).setUv(u1, 1).setColor(cr, cg, cb, a);
        buffer.addVertex(matrix, x + ax + bx, y + ay + by, z + az + bz).setUv(u1, 0).setColor(cr, cg, cb, a);
        buffer.addVertex(matrix, x - ax + bx, y - ay + by, z - az + bz).setUv(u0, 0).setColor(cr, cg, cb, a);
    }

    public void draw(boolean depthTest) {
        upload(buffer.build(), GLOW, true, depthTest);
        drawSmoke(depthTest);
    }

    /** glow = suma luz, como las chispas; si no, tapa lo que hay detrás, como el humo. */
    private static void upload(MeshData mesh, ResourceLocation texture, boolean glow, boolean depthTest) {
        if (mesh == null) return;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        if (glow) RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        else RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        BufferUploader.drawWithShader(mesh);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
