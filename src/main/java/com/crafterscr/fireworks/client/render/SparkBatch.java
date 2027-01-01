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
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Dibuja chispas brillantes sumando luz. Lo comparten la vista previa y el cielo. */
public final class SparkBatch {
    private static final ResourceLocation GLOW = CraftersFireworks.id("textures/effect/spark.png");
    private final Matrix4f matrix;
    private final BufferBuilder buffer;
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
        quad(x, y, z, size * .625f, rgb, bright);
        if (core > 0) quad(x, y, z, size * .31f, 0xFFFFFF, bright * core);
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
        MeshData mesh = buffer.build();
        if (mesh == null) return;
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, GLOW);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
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
