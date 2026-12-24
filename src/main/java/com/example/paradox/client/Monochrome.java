package com.example.paradox.client;

import com.example.paradox.Paradox;
import com.example.paradox.core.Threshold;
import com.example.paradox.nihil.Raw;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Field;
import java.util.Collection;

final class Monochrome {
    private static PostChain chain;
    private static Object madeFor;
    private static int width, height;
    private static long retry;

    private Monochrome() {}

    static void apply(float partial, boolean invert) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        if (chain == null || madeFor != main) {
            if (System.currentTimeMillis() < retry) return;
            try {
                close();
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main,
                        new ResourceLocation(Paradox.MODID, "shaders/post/monochrome.json"));
                madeFor = main;
                width = 0;
            } catch (Exception e) {
                chain = null;
                retry = System.currentTimeMillis() + 10000;
                Threshold.report(e);
                return;
            }
        }
        if (width != main.width || height != main.height) {
            width = main.width;
            height = main.height;
            chain.resize(width, height);
        }
        for (Field f : Raw.fields(PostChain.class)) {
            if (Raw.isStatic(f) || !(Raw.get(chain, f) instanceof Collection<?> l)) continue;
            for (Object o : l) {
                if (!(o instanceof PostPass p)) continue;
                Uniform u = p.getEffect().getUniform("Invert");
                if (u != null) u.set(invert ? 1F : 0F);
            }
        }
        RenderSystem.disableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.resetTextureMatrix();
        chain.process(partial);
        main.bindWrite(true);
        RenderSystem.enableDepthTest();
    }

    static void close() {
        if (chain != null) {
            try {
                chain.close();
            } catch (Throwable ignored) {
            }
        }
        chain = null;
    }
}
