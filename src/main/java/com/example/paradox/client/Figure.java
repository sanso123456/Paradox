package com.example.paradox.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

final class Figure {
    private static final double PX = 0.9375 / 16;

    private static final int[][] PARTS = {
            {-4, 24, -4, 8, 8, 8, 0, 24, 0},
            {-4, 12, -2, 8, 12, 4, 0, 24, 0},
            {-8, 12, -2, 4, 12, 4, -5, 22, 0},
            {4, 12, -2, 4, 12, 4, 5, 22, 0},
            {-4, 0, -2, 4, 12, 4, -2, 12, 0},
            {0, 0, -2, 4, 12, 4, 2, 12, 0},
    };
    static final int HEAD = 0, BODY = 1, RIGHT = 2, LEFT = 3, RIGHT_LEG = 4, LEFT_LEG = 5;

    static final class Pose {
        final double[] pitch = new double[6], roll = new double[6];
    }

    private Figure() {}

    static Pose pose(double age, double reach) {
        Pose p = new Pose();
        double lower = Timeline.smooth((age - Timeline.LAND - 4) / 34.0);
        double fly = Timeline.smooth((age - Timeline.FLOAT) / 40.0);
        double t = age - Timeline.FLOAT;
        double pitch = Math.PI * 0.985 * (1 - lower) + fly * (0.26 + 0.30 * Math.sin(t * 0.045));
        double roll = 0.30 * (1 - lower) - fly * (0.38 + 0.20 * Math.sin(t * 0.038 + 0.8));
        pitch += (Math.PI / 2 - pitch) * reach;
        roll *= 1 - reach;
        p.pitch[RIGHT] = p.pitch[LEFT] = pitch;
        p.roll[RIGHT] = roll;
        p.roll[LEFT] = -roll;
        p.pitch[HEAD] = -0.28 * (1 - lower);
        p.pitch[RIGHT_LEG] = -fly * (0.16 + 0.05 * Math.sin(t * 0.05));
        p.pitch[LEFT_LEG] = -fly * (0.05 + 0.05 * Math.sin(t * 0.05 + 1.3));
        p.pitch[HEAD] += fly * 0.05 * Math.sin(t * 0.03);
        return p;
    }

    private static final class Timeline {
        static final int LAND = com.example.paradox.being.Timeline.LAND, FLOAT = com.example.paradox.being.Timeline.FLOAT;
        static double smooth(double v) { return com.example.paradox.being.Timeline.smooth(v); }
    }

    private static final class Joint {
        final double cp, sp, cr, sr, cy, sy, x, y, z;
        final int[] b;

        Joint(int[] b, double pitch, double roll, double yaw, double x, double y, double z) {
            this.b = b;
            cp = Math.cos(pitch);
            sp = Math.sin(pitch);
            cr = Math.cos(roll);
            sr = Math.sin(roll);
            cy = Math.cos(yaw);
            sy = Math.sin(yaw);
            this.x = x;
            this.y = y;
            this.z = z;
        }

        void put(double[] v, int at, double[] q) {
            double px = q[0] - b[6], py = q[1] - b[7], pz = q[2] - b[8];
            double y1 = py * cp + pz * sp, z1 = pz * cp - py * sp;
            double x2 = px * cr - y1 * sr, y2 = px * sr + y1 * cr;
            px = (x2 + b[6]) * PX;
            py = (y2 + b[7]) * PX;
            pz = (z1 + b[8]) * PX;
            v[at] = x + px * cy + pz * sy;
            v[at + 1] = y + py;
            v[at + 2] = z - px * sy + pz * cy;
        }
    }

    static void draw(VertexConsumer c, Matrix4f m, double x, double y, double z, double yaw, Pose pose, int frame) {
        double[] v = new double[12], q = new double[3];
        for (int part = 0; part < PARTS.length; part++) {
            int[] b = PARTS[part];
            Joint t = new Joint(b, pose.pitch[part], pose.roll[part], yaw, x, y, z);
            for (int face = 0; face < 6; face++) {
                int axis = face >> 1, u = (axis + 1) % 3, w = (axis + 2) % 3;
                for (int i = 0; i < b[3 + u]; i++) {
                    for (int j = 0; j < b[3 + w]; j++) {
                        for (int k = 0; k < 4; k++) {
                            q[axis] = b[axis] + ((face & 1) == 0 ? 0 : b[3 + axis]);
                            q[u] = b[u] + i + (k == 1 || k == 2 ? 1 : 0);
                            q[w] = b[w] + j + (k >= 2 ? 1 : 0);
                            t.put(v, k * 3, q);
                        }
                        square(c, m, Paint.hash(part * 6 + face, i * 16 + j, frame) < 0.5, v);
                    }
                }
                edge(c, m, t, v, q, axis, u, w, face & 1, 0.45, true);
                edge(c, m, t, v, q, axis, u, w, face & 1, 0.95, false);
            }
        }
    }

    private static void edge(VertexConsumer c, Matrix4f m, Joint t, double[] v, double[] q, int axis, int u, int w, int far, double grow, boolean white) {
        int[] b = t.b;
        for (int k = 0; k < 4; k++) {
            q[axis] = b[axis] + (far == 0 ? -grow : b[3 + axis] + grow);
            q[u] = b[u] + (k == 1 || k == 2 ? b[3 + u] + grow : -grow);
            q[w] = b[w] + (k >= 2 ? b[3 + w] + grow : -grow);
            t.put(v, k * 3, q);
        }
        double ax = v[3] - v[0], ay = v[4] - v[1], az = v[5] - v[2], bx = v[9] - v[0], by = v[10] - v[1], bz = v[11] - v[2];
        double facing = (ay * bz - az * by) * v[0] + (az * bx - ax * bz) * v[1] + (ax * by - ay * bx) * v[2];
        if (far == 1 ? facing > 0 : facing < 0) square(c, m, white, v);
    }

    private static void square(VertexConsumer c, Matrix4f m, boolean white, double[] v) {
        Paint.quad(c, m, white, v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]);
    }
}
