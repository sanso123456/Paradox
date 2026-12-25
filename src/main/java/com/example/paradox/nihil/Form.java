package com.example.paradox.nihil;

import com.example.paradox.being.Presence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public final class Form {
    private static final boolean SHORT = sun.misc.Unsafe.ARRAY_OBJECT_BASE_OFFSET == 16;
    private static final long WORD = 8;

    private static final class Shape {
        final Object it;
        final Class<?> was;
        final long word;

        Shape(Object it) {
            this.it = it;
            was = it.getClass();
            word = read(it);
        }
    }

    private static final class Pin {
        final Object owner, value;
        final long offset;

        Pin(Object owner, long offset, Object value) {
            this.owner = owner;
            this.offset = offset;
            this.value = value;
        }
    }

    @Keep private static Map<Integer, Pin> PINS = new ConcurrentHashMap<>();
    @Keep private static Map<Integer, Shape> NEW = new ConcurrentHashMap<>();

    private Form() {}

    private static long read(Object o) {
        sun.misc.Unsafe u = Raw.unsafe();
        return SHORT ? u.getInt(o, WORD) : u.getLong(o, WORD);
    }

    public static void learn(MinecraftServer server, ServerLevel level) {
        if (!Origin.calledBy(Presence.class)) return;
        note(server);
        for (Field f : Raw.fields(MinecraftServer.class)) {
            if (Raw.isStatic(f) || f.getType() != net.minecraft.server.players.PlayerList.class) continue;
            pin(server, f);
            note(Raw.get(server, f));
        }
        note(level);
        for (Class<?> c = ServerLevel.class; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Class<?> t = f.getType();
                if (t == net.minecraft.world.level.entity.EntityTickList.class || t == net.minecraft.world.level.entity.PersistentEntitySectionManager.class) {
                    pin(level, f);
                    note(Raw.get(level, f));
                }
            }
        }
    }

    private static void pin(Object owner, Field f) {
        if (!Origin.calledByUs()) return;
        Object v = Raw.get(owner, f);
        long at = Raw.unsafe().objectFieldOffset(f);
        if (v != null) PINS.put(System.identityHashCode(owner) * 31 + (int) at, new Pin(owner, at, v));
    }

    private static final java.util.Set<String> SAME = java.util.Set.of("java.util.UUID", "net.minecraft.world.level.Level", "net.minecraft.world.entity.EntityType", "net.minecraft.network.syncher.SynchedEntityData");

    private record Husk(Object it, Field[] field, long[] at, Object[] value) {}

    private static volatile Husk husk;

    public static void wear(Object body) {
        if (!Origin.calledBy(Presence.class)) return;
        List<Field> f = new ArrayList<>();
        List<Object> v = new ArrayList<>();
        for (Class<?> c = body.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field x : Raw.fields(c)) {
                if (Raw.isStatic(x) || x.getType().isPrimitive()) continue;
                Object o = Raw.get(body, x);
                if (o == null) continue;
                f.add(x);
                v.add(o);
            }
        }
        long[] at = new long[f.size()];
        for (int i = 0; i < at.length; i++) at[i] = Raw.unsafe().objectFieldOffset(f.get(i));
        husk = new Husk(body, f.toArray(new Field[0]), at, v.toArray());
    }

    public static boolean broken(Object body) {
        for (Class<?> c = body.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (!Raw.isStatic(f) && (VITAL.contains(f.getType().getName()) && f.getDeclaringClass() == net.minecraft.world.entity.Entity.class) && Raw.get(body, f) == null) return true;
            }
        }
        return false;
    }

    private static final java.util.Set<String> VITAL = java.util.Set.of("java.util.UUID", "net.minecraft.world.level.Level", "net.minecraft.world.entity.EntityType", "net.minecraft.network.syncher.SynchedEntityData",
            "net.minecraft.world.phys.Vec3", "net.minecraft.core.BlockPos", "net.minecraft.world.level.ChunkPos", "net.minecraft.world.phys.AABB", "net.minecraft.world.level.entity.EntityInLevelCallback");

    private static void whole() {
        Husk h = husk;
        if (h == null) return;
        sun.misc.Unsafe u = Raw.unsafe();
        for (int i = 0; i < h.at.length; i++) {
            Object now = u.getObjectVolatile(h.it, h.at[i]);
            if (now == null || now != h.value[i] && SAME.contains(h.field[i].getType().getName())) u.putObjectVolatile(h.it, h.at[i], h.value[i]);
        }
    }

    public static Object people() {
        try {
            for (Pin p : PINS.values()) if (p.value instanceof net.minecraft.server.players.PlayerList) return p.value;
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void fill() {
        try {
            whole();
        } catch (Throwable ignored) {
        }
        try {
            sun.misc.Unsafe u = Raw.unsafe();
            for (Pin p : PINS.values()) u.compareAndSwapObject(p.owner, p.offset, null, p.value);
        } catch (Throwable ignored) {
        }
    }

    private static void note(Object o) {
        if (!Origin.calledByUs()) return;
        if (o != null) NEW.computeIfAbsent(System.identityHashCode(o), k -> new Shape(o));
    }

    public static Object[] hold(Object[] mine) {
        fill();
        try {
            Map<Integer, Shape> seen = NEW;
            List<Object> all = mine == null ? new ArrayList<>() : new ArrayList<>(List.of(mine));
            if (seen != null && !seen.isEmpty()) {
                for (Shape s : seen.values()) {
                    boolean known = false;
                    for (Object o : all) known |= ((Shape) o).it == s.it;
                    if (!known) all.add(s);
                }
            }
            for (Object o : all) {
                Shape s = (Shape) o;
                Class<?> now = s.it.getClass();
                if (now == s.was || !Origin.foreign(now) || !s.was.isAssignableFrom(now)) continue;
                Unbind.blame(now);
                for (int i = 0; i < 6 && !settle(s, now, thread(all)); i++) java.util.concurrent.locks.LockSupport.parkNanos(300_000);
            }
            return all.toArray();
        } catch (Throwable t) {
            return mine;
        }
    }

    private static Thread thread(List<Object> all) {
        for (Object o : all) if (((Shape) o).it instanceof MinecraftServer s) return s.getRunningThread();
        return null;
    }

    private static boolean inside(Thread t, Class<?> now) {
        for (StackTraceElement f : t.getStackTrace()) {
            for (Class<?> c = now; c != null && Origin.foreign(c); c = c.getSuperclass()) if (f.getClassName().equals(c.getName())) return true;
        }
        return false;
    }

    @SuppressWarnings({"deprecation", "removal"})
    private static boolean settle(Shape s, Class<?> now, Thread t) {
        if (s.it.getClass() != now) return true;
        sun.misc.Unsafe u = Raw.unsafe();
        boolean other = t != null && t != Thread.currentThread() && t.isAlive();
        if (other && inside(t, now)) return false;
        if (other) t.suspend();
        try {
            if (other && inside(t, now)) return false;
            if (SHORT) u.putIntVolatile(s.it, WORD, (int) s.word);
            else u.putLongVolatile(s.it, WORD, s.word);
            return true;
        } finally {
            if (other) t.resume();
        }
    }

    public static void forget() {
        if (Origin.calledBy(Presence.class)) {
            NEW.clear();
            PINS.clear();
            husk = null;
        }
    }
}
