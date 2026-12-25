package com.example.paradox.nihil;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

public final class Unbind {
    private static final int DEPTH = 4, MANY = 4096;

    private static int known = -1;
    private static List<Class<?>> mods = List.of();
    @Keep private static Map<Class<?>, Boolean> SHAPES = new HashMap<>();

    private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private long end;
    private final boolean plain;
    public final List<Object> found = new ArrayList<>();
    public int released;

    private final Map<Object, Boolean> judged = new IdentityHashMap<>();
    private final Set<UUID> living;

    private Unbind(long millis, boolean plain, Set<UUID> living) {
        this.living = living;
        end = System.nanoTime() + millis * 1_000_000L;
        this.plain = plain;
    }

    public static Unbind run(long millis, boolean plain, Set<UUID> living, List<?> saved, List<?> holders) {
        if (!Origin.calledByUs()) return null;
        look++;
        Unbind u = new Unbind(millis, plain, living);
        for (Object s : saved) {
            for (Class<?> k = s.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                for (Field f : Raw.fields(k)) if (!Raw.isStatic(f) && Raw.get(s, f) instanceof Map<?, ?> m) u.into(m, 0);
            }
        }
        for (Object h : holders) u.guests(h);
        u.end = System.nanoTime() + millis * 1_000_000L;
        List<Class<?>> all = mods();
        for (Class<?> c : all) if (hostile(c)) u.type(c);
        for (int i = 0; i < all.size() && System.nanoTime() < u.end; i++) {
            cursor = Math.floorMod(cursor + 1, all.size());
            if (!hostile(all.get(cursor))) u.type(all.get(cursor));
        }
        u.end = System.nanoTime() + millis * 500_000L;
        u.threads();
        u.roam();
        if (plain) for (Object h : holders) if (h instanceof net.minecraft.server.level.ServerLevel l) u.blocks(l);
        if (!u.found.isEmpty()) u.listeners();
        u.confirm();
        u.escalate();
        for (int i = 0; i < 2; i++) u.cuts.forEach(Runnable::run);
        return u;
    }

    private void guests(Object holder) {
        for (Class<?> c = holder.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(holder, f);
                if (v == null || v instanceof Entity) continue;
                if (Origin.foreign(v.getClass())) {
                    if (!bad(v)) into(v, 0);
                    else {
                        release(v);
                        if (loose(f)) cuts.add(() -> Raw.put(holder, f, null));
                    }
                } else if (v instanceof Collection || v instanceof Object[] || v instanceof Map<?, ?> m && !(m instanceof it.unimi.dsi.fastutil.longs.Long2ObjectMap)) {
                    into(v, 1);
                }
            }
        }
    }

    static int silence() {
        if (!Origin.calledByUs()) return 0;
        int n = 0;
        for (Class<?> c = MinecraftForge.EVENT_BUS.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || !(Raw.get(MinecraftForge.EVENT_BUS, f) instanceof Map<?, ?> m)) continue;
                for (Object k : m.keySet().toArray()) {
                    Class<?> of = k instanceof Class<?> x ? x : k.getClass();
                    if (!hostile(of)) continue;
                    try {
                        Raw.unregister(MinecraftForge.EVENT_BUS, k);
                        if (!of.isHidden()) SILENCED.add(k);
                        n++;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        return n;
    }

    @Keep private static List<Object> SILENCED = new ArrayList<>();

    private void type(Class<?> c) {
        if (!Raw.started(c)) return;
        for (Field f : Raw.fields(c)) if (Raw.isStatic(f) && !f.getType().isPrimitive()) root(f);
    }

    @Keep private static Set<String> HOSTILE = new java.util.HashSet<>();
    private static int cursor = -1;
    private final List<Runnable> cuts = new ArrayList<>();

    static void hostiles(java.util.Set<String> out) { out.addAll(HOSTILE); }

    static void seal(java.util.Set<String> families) { HOSTILE.addAll(families); }

    static void blame(Class<?> c) {
        if (Origin.foreign(c)) HOSTILE.add(Origin.family(c));
    }

    private static boolean hostile(Class<?> c) {
        return !HOSTILE.isEmpty() && Origin.foreign(c) && HOSTILE.contains(Origin.family(c));
    }

    private static boolean loose(Field f) {
        return !Modifier.isFinal(f.getModifiers()) || hostile(f.getDeclaringClass());
    }

    private static List<Class<?>> mods() {
        List<Class<?>> all = Raw.classes(Unbind.class.getClassLoader());
        if (all.size() != known || mods == null) {
            known = all.size();
            List<Class<?>> l = new ArrayList<>();
            for (Class<?> c : all) if (Origin.foreign(c)) l.add(c);
            mods = l;
        }
        return mods;
    }

    private void root(Field f) {
        Object v = Raw.get(null, f);
        if (v == null) return;
        if (!bad(v)) {
            into(v, 0);
        } else {
            release(v);
            if (loose(f)) cuts.add(() -> Raw.put(null, f, null));
        }
    }

    private void into(Object v, int depth) {
        if (v == null || depth > DEPTH || System.nanoTime() > end) return;
        if (v instanceof java.lang.ref.Reference<?> r) v = r.get();
        if (v instanceof AtomicReference<?> r) {
            if (bad(r.get())) {
                release(r.get());
                cuts.add(() -> r.set(null));
            } else into(r.get(), depth + 1);
            return;
        }
        if (v == null || !seen.add(v)) return;
        Object o = v;
        if (v instanceof Map<?, ?> m) {
            Object[] in;
            try {
                in = m.size() > MANY ? new Object[0] : Raw.entries(m);
            } catch (Throwable t) {
                return;
            }
            for (Object x : in) {
                if (!(x instanceof Map.Entry<?, ?> e)) continue;
                Object k, w;
                try {
                    k = e.getKey();
                    w = e.getValue();
                } catch (Throwable t) {
                    continue;
                }
                if (k instanceof UUID u && living.contains(u) && !(w instanceof Entity)) continue;
                Object which = bad(w) ? w : bad(k) ? k : null;
                if (which == null) {
                    into(w, depth + 1);
                } else {
                    release(which);
                    cuts.add(() -> Raw.drop(m, k));
                }
            }
        } else if (v instanceof Collection<?> c) {
            Object[] in = Raw.inside(c);
            if (in.length > MANY) in = Arrays.copyOf(in, MANY);
            boolean any = false;
            for (Object x : in) {
                if (bad(x)) {
                    any = true;
                    release(x);
                } else into(x, depth + 1);
            }
            if (any) cuts.add(() -> Raw.drop(c, this::bad));
        } else if (v instanceof Object[] a) {
            if (a.length > MANY) return;
            for (int i = 0; i < a.length; i++) {
                if (bad(a[i])) {
                    release(a[i]);
                    int at = i;
                    cuts.add(() -> a[at] = null);
                } else into(a[i], depth + 1);
            }
        } else if ((Origin.foreign(v.getClass()) || carrier(v)) && !(v instanceof Entity) && !(v instanceof Class)) {
            for (Class<?> k = v.getClass(); k != null && k != Object.class && k != Thread.class && (Origin.foreign(k) || carrier(v)); k = k.getSuperclass()) {
                for (Field f : Raw.fields(k)) {
                    if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                    Object w = Raw.get(v, f);
                    if (bad(w)) {
                        release(w);
                        if (loose(f)) cuts.add(() -> Raw.put(o, f, null));
                    } else into(w, depth + 1);
                }
            }
        }
    }

    private boolean bad(Object o) {
        if (o == null) return false;
        if (o instanceof Entity e) return Nonbeing.test(e) || hidden(e);
        return being(o);
    }

    private static boolean carrier(Object o) {
        Class<?> c = o.getClass();
        if (o instanceof Thread || o instanceof Entity) return false;
        if (c.isHidden() || c == net.minecraft.server.TickTask.class) return true;
        String n = c.getName();
        return n.startsWith("java.util.concurrent.") && (o instanceof Runnable || o instanceof java.util.concurrent.Callable)
                || n.startsWith("net.minecraftforge.eventbus.") && o instanceof net.minecraftforge.eventbus.api.IEventListener;
    }

    private boolean holds(Object o, int depth) {
        Boolean before = judged.get(o);
        if (before != null) return before;
        judged.put(o, false);
        boolean yes = false;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(o, f);
                if (v == null || v == o) continue;
                if (v instanceof Entity e) yes |= Origin.foreign(e.getClass()) && bad(e);
                else if (carrier(v)) yes |= depth < 6 && holds(v, depth + 1);
                else yes |= being(v);
            }
        }
        judged.put(o, yes);
        return yes;
    }

    private void threads() {
        ThreadGroup g = Thread.currentThread().getThreadGroup();
        for (ThreadGroup up; (up = g.getParent()) != null; ) g = up;
        Thread[] all = new Thread[g.activeCount() + 32];
        int n = g.enumerate(all, true);
        for (int i = 0; i < n; i++) {
            Thread t = all[i];
            memory(t);
            if (t == Thread.currentThread()) continue;
            Object r = Raw.targetOf(t);
            int was = released;
            if (Origin.foreign(t.getClass())) into(t, 0);
            if (r != null && (Origin.foreign(r.getClass()) || carrier(r))) {
                if (bad(r)) release(r);
                into(r, 0);
            }
            if (released != was || WARNED.containsKey(t)) stop(t);
        }
    }

    @Keep private static List<Field> LOCALS = java.util.stream.Stream.of("threadLocals", "inheritableThreadLocals").map(n -> Raw.named(Thread.class, n)).filter(java.util.Objects::nonNull).toList();

    private void memory(Thread t) {
        for (Field l : LOCALS) {
            Object map = Raw.get(t, l);
            Field table = map == null ? null : Raw.named(map.getClass(), "table");
            if (!(Raw.get(map, table) instanceof Object[] a)) continue;
            for (Object x : a) {
                Field f = x == null ? null : Raw.named(x.getClass(), "value");
                Object v = Raw.get(x, f);
                if (v == null) continue;
                if (bad(v)) {
                    release(v);
                    cuts.add(() -> Raw.put(x, f, null));
                } else if (Origin.foreign(v.getClass()) || v instanceof Collection || v instanceof Map || v instanceof Object[] || v instanceof AtomicReference || v instanceof java.lang.ref.Reference) into(v, 1);
            }
        }
    }

    @Keep private static Map<Thread, Integer> WARNED = new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings({"deprecation", "removal"})
    static void stop(Thread t) {
        if (!Origin.calledByUs()) return;
        Object r = Raw.targetOf(t);
        if (t == Thread.currentThread() || !Origin.foreign(r != null ? r.getClass() : t.getClass())) return;
        t.interrupt();
        int n = WARNED.merge(t, 1, Integer::sum);
        if (n < 2) return;
        try {
            if (n > 4 && freeze(t)) return;
            t.stop();
        } catch (Throwable ignored) {
        }
    }

    @Keep private static Set<Thread> ICE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    @SuppressWarnings({"deprecation", "removal"})
    private static boolean freeze(Thread t) {
        if (!Origin.calledByUs()) return false;
        if (ICE.contains(t)) {
            t.suspend();
            return true;
        }
        java.lang.management.ThreadMXBean eye = java.lang.management.ManagementFactory.getThreadMXBean();
        for (int i = 0; i < 20; i++) {
            t.suspend();
            boolean held = true;
            try {
                java.lang.management.ThreadInfo[] in = eye.getThreadInfo(new long[]{t.getId()}, true, true);
                held = in.length == 0 || in[0] == null || in[0].getLockedMonitors().length > 0 || in[0].getLockedSynchronizers().length > 0 || loading(in[0].getStackTrace());
            } catch (Throwable ignored) {
            }
            if (!held) {
                ICE.add(t);
                return true;
            }
            t.resume();
            java.util.concurrent.locks.LockSupport.parkNanos(200_000);
        }
        return false;
    }

    static boolean iced(Thread t) { return ICE.contains(t); }

    private static boolean loading(StackTraceElement[] st) {
        for (StackTraceElement f : st) {
            String n = f.getClassName();
            if (n.startsWith("java.lang.ClassLoader") || n.startsWith("cpw.mods.") || n.startsWith("java.io.") || n.startsWith("sun.nio.") || n.startsWith("java.util.zip.") || f.getMethodName().equals("<clinit>")) return true;
        }
        return false;
    }

    @SuppressWarnings({"deprecation", "removal"})
    private static void thaw() {
        if (!Origin.calledByUs()) return;
        for (Thread t : ICE) {
            try {
                t.resume();
            } catch (Throwable ignored) {
            }
        }
        ICE.clear();
        WARNED.clear();
    }

    private boolean being(Object o) {
        Class<?> c = o.getClass();
        if (carrier(o)) return holds(o, 0);
        if (!Origin.foreign(c) || o instanceof Collection || o instanceof Map || o instanceof Class || c.isEnum()) return false;
        Boolean before = judged.get(o);
        if (before != null) return before;
        if (!SHAPES.computeIfAbsent(c, Unbind::shaped)) return false;
        int numbers = 0;
        long print = 0;
        boolean place = false, tied = false, bar = false;
        UUID id = null;
        for (; c != null && Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f)) continue;
                Class<?> t = f.getType();
                if (t.isPrimitive()) {
                    if (t == double.class || t == float.class) numbers++;
                    print = print * 31 + Raw.number(o, f);
                    continue;
                }
                Object v = Raw.get(o, f);
                if (v instanceof AtomicReference<?> r) v = r.get();
                if (v instanceof Vec3 p) {
                    place = true;
                    print = print * 31 + p.hashCode();
                } else if (v instanceof Entity) tied |= Nonbeing.test(v);
                else if (v instanceof ServerBossEvent) bar = true;
                else if (v instanceof UUID u) {
                    if (id == null && !living.contains(u)) id = u;
                    tied |= Nonbeing.known(u);
                } else if (v instanceof Number) print = print * 31 + Raw.number(o, f);
            }
        }
        boolean yes = (place || numbers >= 3) && (tied || plain && bar || plain && id != null && restless(id, print));
        judged.put(o, yes);
        return yes;
    }

    private static final int RESTLESS = 4;
    @Keep private static Map<UUID, long[]> PULSE = new HashMap<>();
    private static int look;

    @Keep private static Map<String, int[]> REGEN = new HashMap<>();
    @Keep private static Set<String> ESCALATE = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static boolean hunting() { return !ESCALATE.isEmpty(); }

    private void confirm() {
        if (!plain) return;
        java.util.Set<String> now = new java.util.HashSet<>();
        for (Object o : found) {
            if (o instanceof Entity) continue;
            Class<?> c = o.getClass();
            if (Origin.foreign(c)) now.add(Origin.family(c));
        }
        for (String fam : now) {
            int[] r = REGEN.computeIfAbsent(fam, k -> new int[]{0, look});
            if (r[1] != look) {
                r[0]++;
                r[1] = look;
            }
            if (r[0] >= 2 && ESCALATE.add(fam)) {
                HOSTILE.add(fam);
                Voice.say("[Paradox] a being keeps rebuilding itself; its whole kind is torn out at the root: " + fam);
            }
        }
        REGEN.entrySet().removeIf(e -> !now.contains(e.getKey()) && !ESCALATE.contains(e.getKey()) && look - e.getValue()[1] > 40);
    }

    private void escalate() {
        if (ESCALATE.isEmpty()) return;
        long stop = System.nanoTime() + 20_000_000L;
        for (Class<?> c : mods()) {
            if (System.nanoTime() > stop) break;
            if (Origin.foreign(c) && ESCALATE.contains(Origin.family(c))) type(c);
        }
        reap();
    }

    private void reap() {
        try {
            ThreadGroup g = Thread.currentThread().getThreadGroup();
            for (ThreadGroup up; (up = g.getParent()) != null; ) g = up;
            Thread[] all = new Thread[g.activeCount() + 32];
            int n = g.enumerate(all, true);
            for (int i = 0; i < n; i++) {
                Thread t = all[i];
                if (t == null || t == Thread.currentThread()) continue;
                Object r = Raw.targetOf(t);
                Class<?> tc = r != null ? r.getClass() : t.getClass();
                if (Origin.foreign(tc) && ESCALATE.contains(Origin.family(tc))) {
                    stop(t);
                } else if (ghost(r) || ghost(t)) {
                    t.interrupt();
                    freeze(t);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean ghost(Object o) {
        if (o == null) return false;
        Class<?> c = o.getClass();
        try {
            if (c.isHidden()) {
                Class<?> host = c.getNestHost();
                if (host != null) c = host;
            }
            if (c == Thread.class || c.getClassLoader() == Unbind.class.getClassLoader()) return false;
            Module m = c.getModule();
            if (m != null && ModuleLayer.boot().modules().contains(m)) return false;
            ClassLoader cl = c.getClassLoader();
            if (cl == null || cl == ClassLoader.getSystemClassLoader() || cl == ClassLoader.getPlatformClassLoader()) return false;
            java.security.ProtectionDomain pd = c.getProtectionDomain();
            java.security.CodeSource cs = pd == null ? null : pd.getCodeSource();
            return cs == null || cs.getLocation() == null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean restless(UUID id, long print) { return restless(id, print, RESTLESS); }

    private static boolean restless(UUID id, long print, int limit) {
        long[] p = PULSE.get(id);
        if (p == null) {
            PULSE.put(id, new long[]{print, 0, look});
            return false;
        }
        if (p[2] != look) {
            p[1] = p[0] == print ? 0 : p[1] + 1;
            p[0] = print;
            p[2] = look;
        }
        return p[1] >= limit;
    }

    private static boolean shaped(Class<?> c) {
        int numbers = 0;
        boolean place = false, sight = false;
        for (; c != null && Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f)) continue;
                Class<?> t = f.getType();
                if (t == double.class || t == float.class) numbers++;
                if (t == Vec3.class || t == AtomicReference.class || t == Object.class) place = true;
                if (t == UUID.class || t == AtomicReference.class || Entity.class.isAssignableFrom(t) || t.isAssignableFrom(ServerBossEvent.class)
                        || ServerBossEvent.class.isAssignableFrom(t)) sight = true;
            }
        }
        return sight && (place || numbers >= 3);
    }

    private void release(Object o) {
        released++;
        if (o instanceof Entity) return;
        if (found.stream().anyMatch(x -> x == o)) return;
        found.add(o);
        hollow(o);
    }

    private static void hollow(Object o) {
        if (!Origin.calledByUs()) return;
        for (Class<?> c = o.getClass(); c != null && Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(o, f);
                if (v instanceof ServerBossEvent bar) {
                    Raw.hush(bar);
                } else if (v instanceof Entity e && !Nonbeing.exempt(e)) {
                    Nonbeing.add(e);
                } else {
                    still(v);
                }
            }
        }
    }

    static void still(Object v) {
        if (!Origin.calledByUs()) return;
        try {
            if (v instanceof Thread t) {
                Object r = Raw.targetOf(t);
                if (t != Thread.currentThread() && Origin.foreign(r != null ? r.getClass() : t.getClass())) stop(t);
            } else if (v instanceof java.util.Timer x) {
                x.cancel();
            } else if (v instanceof java.util.concurrent.ExecutorService x) {
                if (!shared(x)) x.shutdownNow();
            }
        } catch (Throwable ignored) {
        }
    }

    static boolean shared(Object pool) {
        if (pool == java.util.concurrent.ForkJoinPool.commonPool()) return true;
        for (Field f : Raw.fields(net.minecraft.Util.class)) if (Raw.isStatic(f) && Raw.get(null, f) == pool) return true;
        return false;
    }

    @Keep private static Field LEVEL = Raw.typed(Entity.class, net.minecraft.world.level.Level.class);

    @Keep private static java.util.Queue<java.lang.ref.WeakReference<Entity>> BORN = new java.util.concurrent.ConcurrentLinkedQueue<>();
    @Keep private static java.util.concurrent.atomic.AtomicInteger COUNT = new java.util.concurrent.atomic.AtomicInteger();

    public static void born(Entity e) {
        if (!(e instanceof net.minecraft.world.entity.LivingEntity) || !Origin.foreign(e.getClass())) return;
        if (LEVEL != null && !(Raw.get(e, LEVEL) instanceof net.minecraft.server.level.ServerLevel)) return;
        BORN.add(new java.lang.ref.WeakReference<>(e));
        if (COUNT.incrementAndGet() > 16384 && BORN.poll() != null) COUNT.decrementAndGet();
    }

    private void roam() {
        for (java.util.Iterator<java.lang.ref.WeakReference<Entity>> i = BORN.iterator(); i.hasNext(); ) {
            Entity e = i.next().get();
            if (e == null) {
                i.remove();
                COUNT.decrementAndGet();
                continue;
            }
            if (Nonbeing.exempt(e)) continue;
            UUID id = Nonbeing.id(e);
            if (id == null || living.contains(id)) continue;
            if (!Nonbeing.test(e)) {
                if (hidden(e)) {
                    Root.rouse(e);
                    released++;
                    PULSE.remove(id);
                }
            } else if (restless(id, print(e), 2)) {
                Root.rouse(e);
                PULSE.remove(id);
                if (hostile(e.getClass())) Fence.seal(e.getClass());
                blame(e.getClass());
                hollow(e);
                silence();
            }
        }
    }

    private static long print(Entity e) { return e.tickCount * 31L + Nonbeing.place(e).hashCode(); }

    static void tasks(Object server) {
        if (HOSTILE.isEmpty()) return;
        for (Class<?> c = server.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive() || !(Raw.get(server, f) instanceof java.util.Queue<?> q) || q.isEmpty()) continue;
                Raw.drop(q, o -> o != null && carrier(o) && enemy(o, 0));
            }
        }
    }

    @Keep private static Set<String> MET = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static void met(Class<?> c) {
        if (!Origin.calledByUs()) return;
        if (Origin.foreign(c)) MET.add(Origin.family(c));
    }

    public static boolean met() {
        if (!Origin.calledByUs()) return false;
        Set<String> s = MET;
        return s == null || !s.isEmpty();
    }

    static Class<?> known(String name) {
        Class<?> c = found(name);
        return c != null && Origin.foreign(c) && (MET.contains(Origin.family(c)) || HOSTILE.contains(Origin.family(c))) ? c : null;
    }

    static boolean enemy(String name) {
        if (HOSTILE.isEmpty()) return false;
        Class<?> c = found(name);
        return c != null && hostile(c);
    }

    private static Class<?> found(String name) {
        try {
            int cut = name.indexOf("$$Lambda");
            if (cut < 0) cut = name.indexOf('/');
            Class<?> c = Class.forName(cut > 0 ? name.substring(0, cut) : name, false, Unbind.class.getClassLoader());
            return c;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean enemy(Object o, int depth) {
        if (hostile(o.getClass())) return true;
        if (depth > 6 || !carrier(o)) return false;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(o, f);
                if (v != null && v != o && enemy(v, depth + 1)) return true;
            }
        }
        return false;
    }

    private void blocks(net.minecraft.server.level.ServerLevel level) {
        for (Class<?> c = level.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || !(Raw.get(level, f) instanceof List<?> l) || l.isEmpty() || l.size() > MANY * 4) continue;
                List<Object> out = new ArrayList<>();
                for (Object o : Raw.inside(l)) if (o instanceof net.minecraft.world.level.block.entity.TickingBlockEntity && post(o, 0)) out.add(o);
                if (!out.isEmpty()) cuts.add(() -> Raw.drop(l, out::contains));
            }
        }
    }

    private boolean post(Object o, int depth) {
        if (depth > 3 || o == null) return false;
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(o, f);
                if (v instanceof net.minecraft.world.level.block.entity.BlockEntity b) {
                    if (!Origin.foreign(b.getClass()) || !throne(b)) continue;
                    release(b);
                    if (b.getLevel() != null) b.getLevel().removeBlock(b.getBlockPos(), false);
                    return true;
                }
                if (v instanceof net.minecraft.world.level.block.entity.TickingBlockEntity && v != o && post(v, depth + 1)) return true;
            }
        }
        return false;
    }

    private boolean throne(Object b) {
        for (Class<?> c = b.getClass(); Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                Object v = Raw.isStatic(f) || f.getType().isPrimitive() ? null : Raw.get(b, f);
                if (v instanceof ServerBossEvent || v instanceof Entity e && Origin.foreign(e.getClass()) && bad(e)) return true;
            }
        }
        return false;
    }

    private boolean hidden(Entity e) {
        if (!plain || !Origin.foreign(e.getClass()) || !(e instanceof net.minecraft.world.entity.LivingEntity) || Nonbeing.exempt(e)) return false;
        UUID id = Nonbeing.id(e);
        if (id == null || living.contains(id)) return false;
        boolean shows = LEVEL != null && Raw.get(e, LEVEL) instanceof net.minecraft.server.level.ServerLevel && restless(id, print(e), 2);
        for (Class<?> c = e.getClass(); !shows && Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) shows |= !Raw.isStatic(f) && Raw.get(e, f) instanceof ServerBossEvent bar && !bar.getPlayers().isEmpty();
        }
        if (!shows) return false;
        Nonbeing.add(e);
        blame(e.getClass());
        hollow(e);
        Voice.say("[Paradox] a being that hid outside the world is gone: " + e.getClass().getName());
        return true;
    }

    private void listeners() {
        for (Object o : found) {
            try {
                Raw.unregister(MinecraftForge.EVENT_BUS, o);
            } catch (Throwable ignored) {
            }
        }
    }

    static void forget() {
        if (!Origin.calledByUs()) return;
        Root.forget();
        thaw();
        for (Object k : SILENCED) {
            try {
                MinecraftForge.EVENT_BUS.register(k);
            } catch (Throwable ignored) {
            }
        }
        SILENCED.clear();
        known = -1;
        SHAPES.clear();
        PULSE.clear();
        HOSTILE.clear();
        REGEN.clear();
        ESCALATE.clear();
    }
}
