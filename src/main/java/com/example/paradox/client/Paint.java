package com.example.paradox.client;

import com.example.paradox.nihil.Keep;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

final class Paint extends RenderType {
    private Paint(String name, Runnable on, Runnable off) {
        super(name, DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 262144, false, false, on, off);
    }

    @Keep static RenderType SOLID = new Paint("paradox_solid", () -> {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
    }, RenderSystem::enableCull);

    @Keep static RenderType FLAT = new Paint("paradox_flat", () -> {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
    }, () -> {
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    });

    private static MultiBufferSource.BufferSource source() {
        return Minecraft.getInstance().renderBuffers().bufferSource();
    }

    static VertexConsumer begin(RenderType t) { return source().getBuffer(t); }

    static void end(RenderType t) { source().endBatch(t); }

    static void enter(Matrix4f projection) {
        RenderSystem.backupProjectionMatrix();
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
    }

    static void leave() {
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }

    static void quad(VertexConsumer c, Matrix4f m, boolean white,
                     double ax, double ay, double az, double bx, double by, double bz,
                     double cx, double cy, double cz, double dx, double dy, double dz) {
        int g = white ? 255 : 0;
        c.vertex(m, (float) ax, (float) ay, (float) az).color(g, g, g, 255).endVertex();
        c.vertex(m, (float) bx, (float) by, (float) bz).color(g, g, g, 255).endVertex();
        c.vertex(m, (float) cx, (float) cy, (float) cz).color(g, g, g, 255).endVertex();
        c.vertex(m, (float) dx, (float) dy, (float) dz).color(g, g, g, 255).endVertex();
    }

    static void screen(VertexConsumer c, boolean white, double x0, double y0, double x1, double y1) {
        quad(c, ONE, white, x0, y0, 0, x1, y0, 0, x1, y1, 0, x0, y1, 0);
    }

    @Keep static Matrix4f ONE = new Matrix4f();

    static double hash(int a, int b, int c) {
        int h = a * 374761393 + b * 668265263 + c * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        h ^= h >>> 16;
        h *= 0x5bd1e995;
        return ((h ^ h >>> 15) & 0xFFFFFF) / (double) 0x1000000;
    }
}
