package com.example.paradox.client;

import com.example.paradox.nihil.Keep;
import com.example.paradox.Paradox;
import com.example.paradox.Settings;
import com.example.paradox.being.Axiom;
import com.example.paradox.being.Presence;
import com.example.paradox.being.Timeline;
import com.example.paradox.core.Threshold;
import com.example.paradox.net.ErasePacket;
import com.example.paradox.net.ScenePacket;
import com.example.paradox.nihil.Eraser;
import com.example.paradox.nihil.Excise;
import com.example.paradox.nihil.Nonbeing;
import com.example.paradox.nihil.Origin;
import com.example.paradox.nihil.Veil;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Stage {
    private static boolean active, scene;
    private static int age, lastAge = -1, since = 100000;
    private static double x, y, z, ox, oy, oz, aimX, aimY, aimZ, yaw, oyaw;
    private static double[] anchor;
    private static ClientLevel level;
    private static long hum, lastErase, lastDeny, lastInvert;
    private static int invert;
    @Keep private static List<Trail> TRAILS = new ArrayList<>();

    @Keep private static Matrix4f POSE = new Matrix4f(), PROJECTION = new Matrix4f();
    private static Vec3 camera = Vec3.ZERO;
    private static boolean seen;

    private record Trail(double x, double y, double z, double w, double h, int born, int seed) {}

    private Stage() {}

    private static boolean shared() {
        return Minecraft.getInstance().hasSingleplayerServer();
    }

    public static void told(ScenePacket p) {
        if (shared()) return;
        if (p.active() && (!active || Math.abs(p.age() - age) > 3)) age = p.age();
        if (active && !p.active()) Nonbeing.clear();
        take(p.active(), p.held(), p.x(), p.y(), p.z(), p.aimX(), p.aimY(), p.aimZ());
        since = p.since();
        List<Item> l = new ArrayList<>();
        for (int i : p.veiled()) l.add(Item.byId(i));
        Veil.set(l);
    }

    private static void take(boolean on, boolean held, double nx, double ny, double nz, double ax, double ay, double az) {
        if (on && !active) {
            ox = x = nx;
            oy = y = ny;
            oz = z = nz;
            lastAge = age < 20 ? -1 : age;
            hum = 0;
            scene = held;
            TRAILS.clear();
        }
        if (!on) scene = false;
        active = on;
        x = nx;
        y = ny;
        z = nz;
        aimX = ax;
        aimY = ay;
        aimZ = az;
    }

    public static void erased(ErasePacket p) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel l = mc.level;
        if (l == null) return;
        long now = System.currentTimeMillis();
        if (p.denied()) {
            if (now - lastDeny > 150) sound("deny", x, y + 1, z, 1.0F, 0.9F + 0.2F * (now % 7) / 7);
            lastDeny = now;
            return;
        }
        Set<Integer> nets = new HashSet<>();
        Set<UUID> ids = new HashSet<>();
        for (ErasePacket.Trace t : p.traces()) {
            if (t.net() >= 0) nets.add(t.net());
            if (t.id() != null) {
                ids.add(t.id());
                Nonbeing.id(t.id());
            }
            TRAILS.add(new Trail(t.x(), t.y(), t.z(), Math.min(8, t.w()), Math.min(12, t.h()), age, t.net()));
        }
        while (TRAILS.size() > 64) TRAILS.remove(0);
        Set<Entity> here = Excise.everyone(l);
        here.removeIf(e -> Nonbeing.exempt(e) || !nets.contains(Nonbeing.net(e)) && !Nonbeing.test(e));
        if (!here.isEmpty()) {
            here.forEach(Nonbeing::add);
            if (mc.player != null && mc.player.getVehicle() != null && here.contains(mc.player.getVehicle())) mc.player.stopRiding();
            Excise.cut(l, here::contains, ids);
        }
        if (now - lastErase > 380 && !p.traces().isEmpty()) {
            lastErase = now;
            ErasePacket.Trace t = p.traces().get(0);
            sound("erase", (t.x() + x) / 2, (t.y() + y) / 2, (t.z() + z) / 2, 1.0F, 0.92F + 0.03F * (now % 6));
        }
        if (!Settings.softFlash && now - lastInvert > 500) {
            lastInvert = now;
            invert = 2;
        }
    }

    public static void hold() {
        if (anchor != null) pin(Minecraft.getInstance().player);
    }

    private static void pin(LocalPlayer p) {
        if (p == null) return;
        p.setDeltaMovement(Vec3.ZERO);
        p.setPos(anchor[0], anchor[1], anchor[2]);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer me = mc.player;
        if (mc.level == null || me == null) {
            if (level != null) leave();
            return;
        }
        if (mc.isPaused()) return;
        if (level != mc.level) {
            level = mc.level;
            active = false;
            anchor = null;
            TRAILS.clear();
        }
        ox = x;
        oy = y;
        oz = z;
        if (shared()) {
            boolean was = active;
            Axiom.View v = sync();
            if (active) {
                int real = (int) Math.min(Integer.MAX_VALUE - 9, v.age());
                age = !was || Math.abs(real - age - 1) > 2 ? real : age + 1;
                since = (int) Math.min(100000, v.age() - v.hit());
                if (!was) {
                    ox = x;
                    oy = y;
                    oz = z;
                }
                if (me.tickCount % 20 == 0) strangers();
                Threshold.pulse(ServerLifecycleHooks.getCurrentServer());
            }
        } else if (active) {
            age++;
            since++;
        }
        if (invert > 0) invert--;
        TRAILS.removeIf(t -> age - t.born > 9 || age < t.born);
        if (!active) {
            anchor = null;
            return;
        }

        if (scene && age < Timeline.FREE) {
            if (anchor == null) anchor = new double[]{me.getX(), me.getY(), me.getZ()};
            pin(me);
        } else {
            anchor = null;
        }

        oyaw = yaw;
        boolean aiming = since < 10 && age >= Timeline.FREE;
        double tx = (aiming ? aimX : me.getX()) - x, tz = (aiming ? aimZ : me.getZ()) - z;
        if (tx * tx + tz * tz > 0.04) {
            double d = Math.IEEEremainder(Math.atan2(tx, tz) - yaw, 2 * Math.PI);
            yaw += d * (aiming ? 0.7 : 0.12);
        }
        sounds(me);
        lastAge = age;
    }

    private static Axiom.View sync() {
        Axiom.View v = Axiom.view();
        ClientLevel l = Minecraft.getInstance().level;
        LocalPlayer me = Minecraft.getInstance().player;
        if (l == null || me == null) return v;
        boolean on = v.active() && Axiom.where(l.dimension().location().toString()) == v.where();
        if (on && !active) age = (int) Math.min(Integer.MAX_VALUE - 9, v.age());
        boolean held = on && v.age() < Timeline.FREE && Presence.held(me.getUUID());
        take(on, held, v.x(), v.y(), v.z(), v.aimX(), v.aimY(), v.aimZ());
        if (held) scene = true;
        return v;
    }

    @Keep private static Map<Integer, Integer> UNKNOWN = new HashMap<>();

    private static void strangers() {
        Set<UUID> known = Eraser.living;
        if (known.isEmpty() || age < Timeline.FREE) return;
        Map<Integer, Integer> still = new HashMap<>();
        Set<Entity> cut = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Entity e : Excise.everyone(level)) {
            if (Nonbeing.exempt(e)) continue;
            if (Nonbeing.test(e)) cut.add(e);
            else if (Origin.foreign(e.getClass()) && !known.contains(Nonbeing.id(e))) {
                int n = UNKNOWN.getOrDefault(System.identityHashCode(e), 0) + 1;
                if (n >= 4) cut.add(e);
                else still.put(System.identityHashCode(e), n);
            }
        }
        UNKNOWN.clear();
        UNKNOWN.putAll(still);
        if (cut.isEmpty()) return;
        cut.forEach(Nonbeing::add);
        Excise.cut(level, cut::contains, Set.of());
    }

    private static void leave() {
        level = null;
        active = scene = false;
        anchor = null;
        TRAILS.clear();
        if (!shared()) {
            Nonbeing.clear();
            Veil.clear();
        }
        Monochrome.close();
    }

    private static boolean passed(int at) { return lastAge < at && age >= at && age < at + 20; }

    private static void sounds(LocalPlayer me) {
        double ground = scene ? me.getY() : y;
        if (scene) {
            if (passed(0)) sound("close", me.getX(), me.getY(), me.getZ(), 1.0F, 1);
            if (passed(Timeline.GROUND)) sound("ground", me.getX(), me.getY(), me.getZ(), 0.9F, 1);
            if (passed(Timeline.RIFT)) sound("rift", x, ground + Timeline.DROP, z, 3.0F, 1);
            if (passed(Timeline.DESCENT)) sound("descent", x, ground + 4, z, 2.5F, 1);
            if (passed(Timeline.LAND)) sound("land", x, ground, z, 2.5F, 1);
        }
        long now = System.currentTimeMillis();
        if (age >= Timeline.FLOAT && now - hum > 7950) {
            hum = now;
            sound("hum", x, y + 1, z, 0.55F, 1);
        }
    }

    private static void sound(String name, double sx, double sy, double sz, float volume, float pitch) {
        ClientLevel l = Minecraft.getInstance().level;
        if (l != null) l.playLocalSound(sx, sy, sz, SoundEvent.createVariableRangeEvent(new ResourceLocation(Paradox.MODID, name)),
                SoundSource.HOSTILE, volume, pitch, false);
    }

    static int noise(double age, boolean hot) {
        double hold = Settings.softFlash ? 6 : hot ? 1 : 2;
        return (int) Math.floor(age / hold);
    }

    private static float partial() { return Minecraft.getInstance().getFrameTime(); }

    private static boolean theatre(double a) { return active && scene && a >= Timeline.COVERED && a < Timeline.WORLD; }

    static void scenery(Matrix4f pose, Matrix4f projection, Vec3 cam) {
        if (shared()) sync();
        if (!active) return;
        POSE.set(pose);
        PROJECTION.set(projection);
        camera = cam;
        seen = true;
        float f = partial();
        double a = age + f;
        if (a < Timeline.WORLD) return;
        double px = ox + (x - ox) * f, py = oy + (y - oy) * f, pz = oz + (z - oz) * f;
        boolean hot = since < 7 && age >= Timeline.FREE;
        VertexConsumer c = Paint.begin(Paint.SOLID);
        double bx = px - cam.x, by = py + Timeline.height(a) - cam.y, bz = pz - cam.z;
        if (hot) {
            int n = noise(a, true);
            bx += 0.12 * (Paint.hash(n, 1, 31) - 0.5);
            bz += 0.12 * (Paint.hash(n, 2, 31) - 0.5);
        }
        if (bx * bx + by * by + bz * bz < 300 * 300) {
            double reach = age >= Timeline.FREE ? Math.max(0, 1 - Math.max(0, since + f - 5) / 9) : 0;
            Figure.draw(c, POSE, bx, by, bz, oyaw + (yaw - oyaw) * f, Figure.pose(a, reach), noise(a, hot));
        }
        for (Trail t : TRAILS) trail(c, t, a, cam, bx, by, bz);
        Paint.end(Paint.SOLID);
    }

    private static void trail(VertexConsumer c, Trail t, double a, Vec3 cam, double bx, double by, double bz) {
        double k = (a - t.born) / 9;
        if (k < 0 || k >= 1) return;
        double vx = t.x - cam.x, vy = t.y - cam.y, vz = t.z - cam.z, l = Math.sqrt(vx * vx + vz * vz);
        if (!(l >= 0.01 && l <= 200)) return;
        double rx = -vz / l, rz = vx / l;
        int n = Math.max(5, Math.min(48, (int) Math.ceil(t.h * 9))), beat = noise(a, true);
        for (int i = 0; i < n; i++) {
            if (Paint.hash(i, t.seed, 41) < k * 1.1) continue;
            double y0 = vy + t.h * i / n, y1 = vy + t.h * (i + 1) / n;
            double off = (Paint.hash(i, t.seed, beat) - 0.5) * (0.35 + 2.6 * k) * Math.max(0.6, t.w);
            double w = t.w * (0.5 + 0.35 * Paint.hash(i, t.seed, 43)) * (1 - 0.5 * k);
            Paint.quad(c, POSE, (i + beat & 1) == 0, vx + rx * (off - w), y0, vz + rz * (off - w), vx + rx * (off + w), y0, vz + rz * (off + w),
                    vx + rx * (off + w), y1, vz + rz * (off + w), vx + rx * (off - w), y1, vz + rz * (off - w));
        }
        if (k > 0.28) return;
        double ex = vx, ey = vy + t.h * 0.5, ez = vz, dx = ex - bx, dz = ez - bz, d = Math.sqrt(dx * dx + dz * dz);
        if (d < 0.01) return;
        double w = 0.05 * (1 - k * 2.5);
        for (int side = -1; side <= 1; side += 2) {
            double hx = bx + dx / d * 0.6 - dz / d * 0.35 * side, hy = by + 1.3, hz = bz + dz / d * 0.6 + dx / d * 0.35 * side;
            for (int i = 0; i < 6; i++) {
                double s = i / 6.0, e = (i + 1) / 6.0;
                double j0 = i == 0 ? 0 : 0.5 * (Paint.hash(i, t.seed + side, beat) - 0.5), j1 = i == 5 ? 0 : 0.5 * (Paint.hash(i + 1, t.seed + side, beat) - 0.5);
                double ax = hx + (ex - hx) * s, ay = hy + (ey - hy) * s + j0, az = hz + (ez - hz) * s;
                double cx = hx + (ex - hx) * e, cy = hy + (ey - hy) * e + j1, cz = hz + (ez - hz) * e;
                Paint.quad(c, POSE, i % 2 == 0, ax, ay - w, az, cx, cy - w, cz, cx, cy + w, cz, ax, ay + w, az);
            }
        }
    }

    static void afterWorld() {
        if (!active || !seen) return;
        double a = age + partial();
        if (theatre(a)) {
            if (Minecraft.getInstance().screen != null) theatre();
        } else if (scene ? a >= 2 : a >= Timeline.WORLD) {
            Monochrome.apply(partial(), invert > 0);
        }
    }

    static void afterAll() {
        if (!active || !seen) return;
        seen = false;
        if (!scene || Minecraft.getInstance().screen != null) return;
        double a = age + partial();
        if (theatre(a)) theatre();
        Theatre.curtain(a);
    }

    private static void theatre() {
        Minecraft mc = Minecraft.getInstance();
        double ground = mc.player == null ? y : anchor != null ? anchor[1] : mc.player.getY();
        Theatre.draw(POSE, PROJECTION, x - camera.x, ground - camera.y, z - camera.z, age + partial());
    }
}
