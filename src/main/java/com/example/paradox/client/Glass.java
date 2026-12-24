package com.example.paradox.client;

import com.example.paradox.core.Threshold;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;

public final class Glass {
    private Glass() {}

    @SuppressWarnings("rawtypes")
    public static java.util.List tooltip(java.util.List in, Object stack) {
        try {
            return Tip.lines(in, stack);
        } catch (Throwable t) {
            return in;
        }
    }

    public static void beforeTick() {
        try {
            Stage.hold();
        } catch (Throwable t) {
            Threshold.report(t);
        }
    }

    public static void afterTick() {
        try {
            Stage.tick();
        } catch (Throwable t) {
            Threshold.report(t);
        }
    }

    public static void scenery(Object pose, Object camera, Object projection) {
        try {
            Stage.scenery(((PoseStack) pose).last().pose(), (Matrix4f) projection, ((Camera) camera).getPosition());
        } catch (Throwable t) {
            Threshold.report(t);
        }
    }

    public static void afterWorld() {
        try {
            Stage.afterWorld();
        } catch (Throwable t) {
            Threshold.report(t);
        }
    }

    public static void afterAll() {
        try {
            Stage.afterAll();
        } catch (Throwable t) {
            Threshold.report(t);
        }
    }
}
