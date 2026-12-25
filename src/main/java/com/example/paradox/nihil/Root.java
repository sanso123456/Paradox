package com.example.paradox.nihil;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.lang.ref.Reference;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class Root {
    private static final int MANY = 4096, NODES = 60_000, DEEP = 9;
    private static volatile long until;

    private record Node(Object it, int depth) {}

    private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Object, Boolean> known = new IdentityHashMap<>();
    private final ArrayDeque<Node> next = new ArrayDeque<>();
    private final List<Runnable> cuts = new ArrayList<>();
    private final long end = System.nanoTime() + 25_000_000L;

    private Root() {}

    @Keep private static Map<Integer, Prey> PREY = new java.util.concurrent.ConcurrentHashMap<>();

    private static final class Prey {
        final java.lang.ref.WeakReference<Entity> it;
        int age;
        int calm;

        Prey(Entity e) {
            it = new java.lang.ref.WeakReference<>(e);
            age = e.tickCount;
        }
    }

    static void rouse(Entity e) {
        if (!Origin.calledByUs()) return;
        until = System.nanoTime() + 3_000_000_000L;
        if (PREY.size() < 256) PREY.putIfAbsent(System.identityHashCode(e), new Prey(e));
    }

    private static void track() {
        PREY.values().removeIf(p -> {
            Entity e = p.it.get();
            if (e == null || !Nonbeing.test(e)) return true;
            if (e.tickCount == p.age) return ++p.calm > 200;
            p.age = e.tickCount;
            p.calm = 0;
            until = System.nanoTime() + 3_000_000_000L;
            return false;
        });
    }

    static void forget() {
        if (!Origin.calledByUs()) return;
        until = 0;
        PREY.clear();
    }

    public static boolean roused() {
        long left = until - System.nanoTime();
        return until != 0 && left > 0 && left <= 3_000_000_000L;
    }

    static void dig(MinecraftServer server, Collection<?> worlds) {
        if (!Origin.calledByUs()) return;
        track();
        if (!roused()) return;
        Root r = new Root();
        r.quick = true;
        r.pools();
        r.walk();
        r.quick = false;
        for (Object p : Raw.inside(server.getPlayerList().getPlayers())) r.add(p, 1);
        r.add(server, 0);
        for (Object w : worlds) r.add(w, 0);
        r.walk();
        for (Runnable c : r.cuts) {
            try {
                c.run();
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean quick;

    private void cut(Runnable c) {
        if (!quick) {
            cuts.add(c);
            return;
        }
        try {
            c.run();
        } catch (Throwable ignored) {
        }
    }

    private void walk() {
        Root r = this;
        while (!r.next.isEmpty() && r.seen.size() < NODES && System.nanoTime() < r.end) {
            Node n = r.next.poll();
            try {
                r.look(n.it, n.depth);
            } catch (Throwable ignored) {
            }
        }
    }

    private void pools() {
        for (Field f : Raw.fields(net.minecraft.Util.class)) if (Raw.isStatic(f) && Raw.get(null, f) instanceof java.util.concurrent.Executor x) add(x, 2);
        add(java.util.concurrent.ForkJoinPool.commonPool(), 2);
        ThreadGroup g = Thread.currentThread().getThreadGroup();
        for (ThreadGroup up; (up = g.getParent()) != null; ) g = up;
        Thread[] all = new Thread[g.activeCount() + 32];
        int n = g.enumerate(all, true);
        for (int i = 0; i < n; i++) {
            Object r = Raw.targetOf(all[i]);
            engine(all[i], r);
            if (r != null && plain(r.getClass())) add(r, 2);
            else if (r != null && !Origin.foreign(r.getClass()) && r.getClass().isHidden()) add(r, 2);
            else if (r == null && !Origin.foreign(all[i].getClass()) && all[i].getClass() != Thread.class) add(all[i], 3);
        }
    }

    private void engine(Thread t, Object r) {
        try {
            if (r != null && r.getClass().getName().contains("ThreadPoolExecutor$Worker")) {
                Object x = Raw.get(r, Raw.named(r.getClass(), "this$0"));
                if (x instanceof java.util.concurrent.ExecutorService e && !Unbind.shared(e) && seen.add(e) && tied(e, 0)) cut(() -> Unbind.still(e));
            } else if (t.getClass().getName().equals("java.util.TimerThread")) {
                Object q = Raw.get(t, Raw.named(t.getClass(), "queue"));
                if (q != null && tied(q, 0)) cut(() -> Unbind.stop(t));
            }
        } catch (Throwable ignored) {
        }
    }

    private void child(Object v, int depth) {
        if (v.getClass().isArray() || v.getClass().isHidden() || plain(v.getClass())) add(v, depth);
    }

    private void add(Object o, int depth) {
        if (o != null && depth <= DEEP && seen.add(o)) next.add(new Node(o, depth));
    }

    private static final String[] DULL = {"net.minecraft.world.level.levelgen.", "net.minecraft.world.level.biome.", "net.minecraft.data.", "net.minecraft.tags.", "net.minecraft.server.packs.", "net.minecraft.commands.",
            "net.minecraft.advancements.", "net.minecraft.world.item.", "net.minecraft.core.", "net.minecraft.world.level.block.", "net.minecraft.world.level.storage.loot.", "net.minecraft.world.level.material.", "net.minecraft.network.chat.",
            "net.minecraft.network.syncher.", "com.mojang.serialization.", "com.mojang.datafixers.", "com.mojang.brigadier.", "net.minecraft.world.phys.", "net.minecraft.resources.", "net.minecraft.gametest."};

    private static boolean plain(Class<?> c) {
        String n = c.getName();
        for (String d : DULL) if (n.startsWith(d)) return false;
        if (n.startsWith("net.minecraft.util.") && !n.startsWith("net.minecraft.util.thread.")) return false;
        return n.startsWith("net.minecraft.") || n.startsWith("java.util.") || n.startsWith("io.netty.") || n.startsWith("net.minecraftforge.common.") || n.startsWith("java.lang.ref.") || n.startsWith("jdk.internal.ref.") || n.startsWith("com.mojang.");
    }

    private static boolean barren(Object o) {
        return o instanceof String || o instanceof Number || o instanceof Class || o instanceof Enum || o instanceof ClassLoader || o instanceof java.util.UUID || o instanceof java.util.Random
                || o instanceof net.minecraft.core.Registry || o instanceof net.minecraft.world.level.block.state.BlockState || o instanceof net.minecraft.world.level.chunk.ChunkAccess
                || o instanceof com.mojang.datafixers.DataFixer || o instanceof net.minecraft.world.level.block.Block || o instanceof net.minecraft.world.item.Item
                || o instanceof net.minecraft.nbt.Tag || o instanceof java.util.logging.Logger || o.getClass().isArray() && o.getClass().getComponentType().isPrimitive();
    }

    private void look(Object o, int depth) {
        if (barren(o) || depth > 1 && o instanceof Entity && !(o instanceof ServerPlayer)) return;
        if ((o instanceof java.util.concurrent.ExecutorService || o instanceof java.util.Timer) && !Unbind.shared(o) && tied(o, 0)) {
            Object dead = o;
            cut(() -> Unbind.still(dead));
            return;
        }
        if (o instanceof Object[] a) {
            if (a.length > MANY * 4) return;
            for (int i = 0; i < a.length; i++) {
                Object v = a[i];
                if (v == null) continue;
                int at = i;
                if (!strange(v)) child(v, depth + 1);
                else if (tied(v, 0)) {
                    if (v instanceof java.util.TimerTask x) cut(x::cancel);
                    Object to = instead(v, a.getClass().getComponentType(), o);
                    if (to != null) cut(() -> a[at] = to);
                }
            }
            return;
        }
        if (o instanceof Map<?, ?> m) {
            if (m.size() <= MANY) for (Object x : Raw.entries(m)) {
                if (!(x instanceof Map.Entry<?, ?> e)) continue;
                Object k = e.getKey(), v = e.getValue();
                if (guilty(k) || guilty(v)) cut(() -> Raw.drop(m, k));
                else if (v != null && !strange(v)) child(v, depth + 1);
            }
            return;
        }
        if (o instanceof Collection<?> c && !o.getClass().getName().startsWith("io.netty.") && !(o instanceof java.util.concurrent.BlockingQueue)) {
            Object[] in = Raw.inside(c);
            if (in.length > MANY) return;
            boolean any = false;
            for (Object v : in) {
                if (guilty(v)) any = true;
                else if (v != null && !strange(v)) child(v, depth + 1);
            }
            if (any) cut(() -> Raw.drop(c, this::guilty));
            return;
        }
        for (Class<?> c = o.getClass(); c != null && c != Object.class && c != Thread.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(o, f);
                if (v == null || v == o) continue;
                if (!strange(v)) {
                    child(v, depth + 1);
                } else if (tied(v, 0)) {
                    Object to = instead(v, f.getType(), o);
                    if (to != null) cut(() -> Raw.put(o, f, to));
                }
            }
        }
    }

    private static boolean strange(Object v) { return !(v instanceof Entity) && Origin.foreign(v.getClass()); }

    private boolean guilty(Object v) { return v != null && strange(v) && tied(v, 0); }

    private boolean tied(Object o, int depth) {
        if (o instanceof Reference<?> r) o = r.get();
        if (o instanceof AtomicReference<?> r) o = r.get();
        if (o instanceof java.util.Optional<?> r) o = r.orElse(null);
        if (o == null || depth > 12) return false;
        if (o instanceof Entity e) return Origin.foreign(e.getClass()) && !Nonbeing.exempt(e) && Nonbeing.test(e);
        if (barren(o)) return false;
        Boolean before = known.get(o);
        if (before != null) return before;
        known.put(o, false);
        boolean yes = false;
        if (o instanceof Object[] a) {
            for (int i = 0; i < a.length && i < 256 && !yes; i++) yes = tied(a[i], depth + 1);
        } else if (Origin.foreign(o.getClass()) || o.getClass().isHidden() || o.getClass().getName().startsWith("java.util.concurrent.") || o instanceof java.util.Timer || o instanceof java.util.TimerTask || o.getClass().getName().equals("java.util.TaskQueue")) {
            for (Class<?> c = o.getClass(); c != null && c != Object.class && !yes; c = c.getSuperclass()) {
                if (!Origin.foreign(c) && !c.isHidden() && !c.getName().startsWith("java.util.concurrent.") && !c.getName().startsWith("java.util.")) break;
                for (Field f : Raw.fields(c)) {
                    if (yes || Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                    yes = tied(Raw.get(o, f), depth + 1);
                }
            }
        }
        known.put(o, yes);
        return yes;
    }

    private static Object instead(Object v, Class<?> type, Object owner) {
        if (v instanceof AbstractContainerMenu && owner instanceof ServerPlayer p) return p.inventoryMenu;
        Class<?> c = v.getClass();
        while (c != null && Origin.foreign(c)) c = c.getSuperclass();
        if (c != null && c != Object.class && !Modifier.isAbstract(c.getModifiers()) && type.isAssignableFrom(c)) {
            try {
                Object n = Raw.unsafe().allocateInstance(c);
                for (Class<?> k = c; k != Object.class; k = k.getSuperclass()) for (Field f : Raw.fields(k)) if (!Raw.isStatic(f)) copy(v, n, f);
                return n;
            } catch (Throwable ignored) {
            }
        }
        return type.isInterface() || type == Object.class ? idle(type == Object.class ? faces(v) : new Class<?>[]{type}) : null;
    }

    private static Class<?>[] faces(Object v) {
        List<Class<?>> l = new ArrayList<>();
        for (Class<?> i : v.getClass().getInterfaces()) if (!Origin.foreign(i)) l.add(i);
        return l.toArray(new Class<?>[0]);
    }

    private static Object idle(Class<?>[] types) {
        if (types.length == 1 && types[0] == Runnable.class) return (Runnable) () -> {};
        if (types.length == 0) return null;
        try {
            return java.lang.reflect.Proxy.newProxyInstance(types[0].getClassLoader() == null ? Root.class.getClassLoader() : types[0].getClassLoader(), types, (p, m, a) -> {
                Class<?> r = m.getReturnType();
                if (m.getName().equals("hashCode")) return System.identityHashCode(p);
                if (m.getName().equals("equals")) return p == a[0];
                if (r == String.class) return "";
                if (r == boolean.class) return false;
                if (r == int.class) return 0;
                if (r == long.class) return 0L;
                if (r == float.class) return 0F;
                if (r == double.class) return 0D;
                return null;
            });
        } catch (Throwable t) {
            return null;
        }
    }

    private static void copy(Object from, Object to, Field f) {
        sun.misc.Unsafe u = Raw.unsafe();
        long at = u.objectFieldOffset(f);
        Class<?> t = f.getType();
        if (!t.isPrimitive()) u.putObject(to, at, u.getObject(from, at));
        else if (t == int.class) u.putInt(to, at, u.getInt(from, at));
        else if (t == long.class) u.putLong(to, at, u.getLong(from, at));
        else if (t == boolean.class) u.putBoolean(to, at, u.getBoolean(from, at));
        else if (t == double.class) u.putDouble(to, at, u.getDouble(from, at));
        else if (t == float.class) u.putFloat(to, at, u.getFloat(from, at));
        else if (t == byte.class) u.putByte(to, at, u.getByte(from, at));
        else if (t == short.class) u.putShort(to, at, u.getShort(from, at));
        else if (t == char.class) u.putChar(to, at, u.getChar(from, at));
    }

    @SuppressWarnings({"deprecation", "removal"})
    public static void strike() {
        if (!roused() || !Origin.calledByUs()) return;
        try {
            for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                Thread t = e.getKey();
                if (t == Thread.currentThread() || Unbind.iced(t) || !acting(e.getValue())) continue;
                t.suspend();
                try {
                    if (acting(t.getStackTrace())) t.stop();
                } finally {
                    t.resume();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean acting(StackTraceElement[] st) {
        boolean any = false;
        for (StackTraceElement f : st) {
            String n = f.getClassName();
            if (n.startsWith("java.lang.ClassLoader") || f.getMethodName().equals("<clinit>")) return false;
            if (n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("sun.") || n.startsWith("io.netty.")) continue;
            if (!Unbind.enemy(n)) return false;
            any = true;
        }
        return any;
    }

    @Keep private static Map<String, Integer> THROWN = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean caught(Class<?> c) {
        if (!Origin.calledByUs()) return false;
        if (THROWN.merge(Origin.family(c), 1, Integer::sum) % 3 == 0) {
            Unbind.blame(c);
            Unbind.silence();
        }
        return true;
    }

    public static boolean theirs(Throwable t) {
        for (int i = 0; t != null && i < 12; i++, t = t.getCause()) {
            for (StackTraceElement f : t.getStackTrace()) {
                String n = f.getClassName();
                if (n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("it.unimi.") || n.startsWith("net.minecraftforge.eventbus.")) continue;
                Class<?> c = Unbind.known(n);
                if (c != null) return caught(c);
                break;
            }
        }
        return false;
    }
}
