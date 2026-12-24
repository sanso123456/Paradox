package com.example.paradox.client;

import com.example.paradox.Settings;
import com.example.paradox.being.Timeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

final class Theatre {
    private static final double RIFT_Y = Timeline.DROP + 1.4;

    private static final int R = 84;
    private static final int ROWS = 2 * R;
    private static int groundAt = Integer.MIN_VALUE;
    private static final int[][] RUNS = new int[ROWS][];

    private Theatre() {}

    static void draw(Matrix4f pose, Matrix4f projection, double x, double y, double z, double age) {
        Paint.enter(Paint.ONE);
        try {
            Paint.screen(Paint.begin(Paint.FLAT), false, -1, -1, 1, 1);
            Paint.end(Paint.FLAT);
        } finally {
            Paint.leave();
        }
        RenderSystem.clear(256, Minecraft.ON_OSX);
        if (age < Timeline.GROUND) return;
        Matrix4f p = new Matrix4f(projection).m22(-1.00002F).m32(-0.100001F);
        Paint.enter(p);
        try {
            VertexConsumer c = Paint.begin(Paint.SOLID);
            ground(c, pose, x, y, z, age);
            if (age >= Timeline.RIFT) rift(c, pose, x, y, z, age);
            if (age >= Timeline.DESCENT - 6 && (age >= Timeline.DESCENT || (int) age % 2 == 0)) {
                double yaw = Math.atan2(-x, -z);
                Figure.draw(c, pose, x, y + Timeline.height(age), z, yaw, Figure.pose(age, 0), Stage.noise(age, false));
            }
            Paint.end(Paint.SOLID);
        } finally {
            Paint.leave();
        }
    }

    private static boolean white(int i, int j, double t) {
        double edge = 5 * Paint.hash(i >> 1, j >> 1, 7) + 2.5 * Paint.hash(i, j, 8);
        for (int k = 0; k < 7; k++) {
            double from = k == 0 ? 0 : 0.26 + 0.075 * k;
            if (t < from) continue;
            double a = k * 2.4 + 0.7, d = k == 0 ? 0 : 14 + 7.5 * k;
            double dx = i + 0.5 - Math.cos(a) * d, dz = j + 0.5 - Math.sin(a) * d;
            double g = (t - from) / (1 - from);
            double r = (k == 0 ? 3.5 : 2.5) * Math.min(1, g * 7) + 14 * g + (k == 0 ? 132 : 84) * Math.pow(g, 5) - 0.75 * edge * Math.min(1, g * 4);
            if (r > 0 && dx * dx + dz * dz < r * r) return true;
        }
        return false;
    }

    private static void ground(VertexConsumer c, Matrix4f m, double x, double y, double z, double age) {
        double t = (age - Timeline.GROUND) / (Timeline.GROUND_END - Timeline.GROUND);
        if (t >= 1) {
            Paint.quad(c, m, true, x - 3000, y, z - 3000, x + 3000, y, z - 3000, x + 3000, y, z + 3000, x - 3000, y, z + 3000);
            shadow(c, m, x, y, z, age);
            return;
        }
        int now = (int) age;
        if (groundAt != now) {
            groundAt = now;
            double s = (now - Timeline.GROUND) / (double) (Timeline.GROUND_END - Timeline.GROUND);
            int[] run = new int[ROWS + 2];
            for (int j = -R; j < R; j++) {
                int n = 0, from = Integer.MIN_VALUE;
                for (int i = -R; i <= R; i++) {
                    boolean w = i < R && white(i, j, s);
                    if (w && from == Integer.MIN_VALUE) from = i;
                    if (!w && from != Integer.MIN_VALUE) {
                        run[n++] = from;
                        run[n++] = i;
                        from = Integer.MIN_VALUE;
                    }
                }
                RUNS[j + R] = java.util.Arrays.copyOf(run, n);
            }
        }
        for (int j = -R; j < R; j++) {
            int[] run = RUNS[j + R];
            for (int k = 0; run != null && k + 1 < run.length; k += 2) {
                Paint.quad(c, m, true, x + run[k], y, z + j, x + run[k + 1], y, z + j, x + run[k + 1], y, z + j + 1, x + run[k], y, z + j + 1);
            }
        }
    }

    private static void shadow(VertexConsumer c, Matrix4f m, double x, double y, double z, double age) {
        if (age < Timeline.DESCENT) return;
        double h = Timeline.height(age);
        disc(c, m, x, y + 0.012, z, 0, 0.62 * (1 - 0.75 * h / Timeline.DROP));
        double s = (age - Timeline.LAND) / 26;
        if (s > 0 && s < 1) disc(c, m, x, y + 0.010, z, 26 * (1 - (1 - s) * (1 - s)), 26 * (1 - (1 - s) * (1 - s)) + 1.8 * (1 - s));
    }

    private static void disc(VertexConsumer c, Matrix4f m, double x, double y, double z, double r0, double r1) {
        double q = r1 > 3 ? 0.5 : 0.125;
        int n = (int) Math.ceil(r1 / q);
        for (int j = -n; j < n; j++) {
            double dz = (j + 0.5) * q;
            double o = r1 * r1 - dz * dz, in = r0 * r0 - dz * dz;
            if (o <= 0) continue;
            double a = Math.round(Math.sqrt(o) / q) * q, b = in > 0 ? Math.round(Math.sqrt(in) / q) * q : 0;
            for (int side = -1; side <= 1; side += 2) {
                Paint.quad(c, m, false, x + side * b, y, z + j * q, x + side * a, y, z + j * q, x + side * a, y, z + (j + 1) * q, x + side * b, y, z + (j + 1) * q);
            }
        }
    }

    private static double open(double age) {
        if (age < Timeline.TORN) return 0;
        double o = 1 - Math.pow(1 - Math.min(1, (age - Timeline.TORN) / 9), 3);
        return o * (1 - Timeline.smooth((age - Timeline.LAND + 6) / 26));
    }

    private static void rift(VertexConsumer c, Matrix4f m, double x, double y, double z, double age) {
        double l = Math.sqrt(x * x + z * z);
        if (l < 0.01) l = 1;
        double rx = -z / l, rz = x / l;
        double bx = x + x / l * 0.9, bz = z + z / l * 0.9, by = y + RIFT_Y;
        double open = open(age);

        double run = Math.min(1, (age - Timeline.RIFT) / 5) * (age < Timeline.LAND ? 1 : open);
        for (int k = 0; k < 9 && run > 0.02; k++) {
            double a = k * 0.698 + 0.5 * Paint.hash(k, 1, 1), u = 0, v = 0, w = 0.085;
            for (int s = 0; s < 7; s++) {
                if (s / 7.0 > run) break;
                double len = (0.7 + 1.3 * Paint.hash(k, s, 2)) * (0.6 + 0.4 * Math.abs(Math.sin(a)));
                double turn = a + 1.5 * (Paint.hash(k, s, 3) - 0.5);
                double u2 = u + Math.cos(turn) * len, v2 = v + Math.sin(turn) * len * 1.15;
                line(c, m, true, bx, by, bz, rx, rz, u, v, u2, v2, w, w * 0.8);
                u = u2;
                v = v2;
                w *= 0.8;
            }
        }
        if (open <= 0) return;

        double q = 0.25, tall = 5.2 * Math.min(1, 0.35 + open);
        int shake = (int) (age / 3);
        for (double v = -tall; v < tall; v += q) {
            double s = Math.abs(v / tall);
            double w = 1.75 * open * Math.pow(1 - s, 0.75);
            int row = (int) Math.round(v / q);
            double lj = 0.75 * (Paint.hash(row, 1, shake) - 0.5) * open, rj = 0.75 * (Paint.hash(row, 2, shake) - 0.5) * open;
            double lean = 0.5 * Math.sin(v * 0.9) * open;
            double u0 = Math.floor((-w + lj + lean) / 0.125) * 0.125, u1 = Math.ceil((w + rj + lean) / 0.125) * 0.125;
            if (u1 > u0) rect(c, m, true, bx, by, bz, rx, rz, u0, v, u1, v + q);
        }

        if (age > Timeline.LAND - 4) return;
        int hold = Settings.softFlash ? 12 : 4;
        int beat = (int) ((age - Timeline.TORN) / hold);
        double fade = 1 - ((age - Timeline.TORN) / hold - beat) * 0.55;
        double strong = age < Timeline.DESCENT ? 1 : 0.62;
        double fx = bx - x / l * 0.25, fz = bz - z / l * 0.25;
        for (int k = 0; k < 13; k++) {
            if (Paint.hash(k, beat, 4) > 0.75 * strong + 0.1) continue;
            double a = (k + Paint.hash(k, beat, 5)) / 13 * 2 * Math.PI;
            double len = (45 + 40 * Paint.hash(k, beat, 6)) * strong, w = (0.5 + 4.2 * Paint.hash(k, beat, 9)) * fade;
            boolean white = Paint.hash(k, beat, 10) < 0.62;
            double off = white ? 0 : -0.02;
            line(c, m, white, fx + x / l * off, by, fz + z / l * off, rx, rz, 0, 0, Math.cos(a) * len, Math.sin(a) * len, 0.03, w);
        }
    }

    private static void rect(VertexConsumer c, Matrix4f m, boolean white, double x, double y, double z, double rx, double rz, double u0, double v0, double u1, double v1) {
        Paint.quad(c, m, white, x + rx * u0, y + v0, z + rz * u0, x + rx * u1, y + v0, z + rz * u1,
                x + rx * u1, y + v1, z + rz * u1, x + rx * u0, y + v1, z + rz * u0);
    }

    private static void line(VertexConsumer c, Matrix4f m, boolean white, double x, double y, double z, double rx, double rz,
                             double u0, double v0, double u1, double v1, double w0, double w1) {
        double du = u1 - u0, dv = v1 - v0, l = Math.sqrt(du * du + dv * dv);
        if (l < 1.0E-4) return;
        double nu = -dv / l, nv = du / l;
        double a = u0 + nu * w0, b = v0 + nv * w0, d = u1 + nu * w1, e = v1 + nv * w1;
        double f = u1 - nu * w1, g = v1 - nv * w1, h = u0 - nu * w0, i = v0 - nv * w0;
        Paint.quad(c, m, white, x + rx * a, y + b, z + rz * a, x + rx * d, y + e, z + rz * d, x + rx * f, y + g, z + rz * f, x + rx * h, y + i, z + rz * h);
    }

    private static final int CX = 32, CY = 18;

    static void curtain(double age) {
        double in = age / Timeline.COVERED;
        double fill = (age - Timeline.WHITE) / (Timeline.WORLD - 1.0 - Timeline.WHITE);
        double out = (age - Timeline.WORLD) / (Timeline.CLEAR - Timeline.WORLD);
        if (in >= 1 && fill < 0 || out >= 1) return;
        Paint.enter(Paint.ONE);
        try {
            VertexConsumer c = Paint.begin(Paint.FLAT);
            for (int i = 0; i < CX; i++) {
                for (int j = 0; j < CY; j++) {
                    double h = 0.65 * Paint.hash(i >> 1, j >> 1, 21) + 0.35 * Paint.hash(i, j, 22);
                    boolean show, white;
                    if (in < 1) {
                        show = in > h * 0.62;
                        white = in < 0.62 + 0.33 * Paint.hash(i, j, 24) && Paint.hash(i, j, 23) < 0.5;
                    } else if (out < 0) {
                        show = fill >= 1 || fill > h;
                        white = true;
                    } else {
                        show = out < h;
                        white = true;
                    }
                    if (show) Paint.screen(c, white, -1 + 2.0 * i / CX, -1 + 2.0 * j / CY, -1 + 2.0 * (i + 1) / CX, -1 + 2.0 * (j + 1) / CY);
                }
            }
            Paint.end(Paint.FLAT);
        } finally {
            Paint.leave();
        }
    }
}
