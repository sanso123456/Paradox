package com.example.paradox.nihil;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class Raw {
    @Keep private static sun.misc.Unsafe U;
    @Keep private static MethodHandles.Lookup ALL;
    @Keep private static MethodHandle OPEN;
    @Keep private static MethodHandle OFFSET;
    @Keep private static Field[] NONE = new Field[0];
    @Keep private static Map<Class<?>, Object> FIELDS = new ConcurrentHashMap<>();
    @Keep private static Map<Field, Object> SLOTS = new ConcurrentHashMap<>();
    @Keep private static Map<String, MethodHandle> BASE = new ConcurrentHashMap<>();

    private record Slot(Object base, long offset, VarHandle handle, long mark) {}

    static {
        sun.misc.Unsafe u = null;
        MethodHandles.Lookup l = null;
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            u = (sun.misc.Unsafe) f.get(null);
            Field impl = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
            l = (MethodHandles.Lookup) u.getObject(u.staticFieldBase(impl), u.staticFieldOffset(impl));
        } catch (Throwable t) {
            System.err.println("[Paradox] no raw access: " + t);
        }
        U = u;
        ALL = l;
        MethodHandle open = null, offset = null;
        try {
            open = l.findVirtual(Class.class, "getDeclaredFields0", MethodType.methodType(Field[].class, boolean.class));
        } catch (Throwable ignored) {
        }
        try {
            Class<?> inner = Class.forName("jdk.internal.misc.Unsafe");
            Object it = l.findStatic(inner, "getUnsafe", MethodType.methodType(inner)).invoke();
            offset = l.findVirtual(inner, "objectFieldOffset", MethodType.methodType(long.class, Field.class)).bindTo(it);
        } catch (Throwable ignored) {
        }
        OPEN = open;
        OFFSET = offset;
    }

    private Raw() {}

    @Keep private static Object GATE;
    private static long gate = -1;

    public static void free() {
        try {
            Object base = GATE;
            if (gate < 0 || base == null) {
                Field f = named(System.class, "security");
                if (f == null) return;
                base = U.staticFieldBase(f);
                if (base == null) return;
                gate = U.staticFieldOffset(f);
                GATE = base;
            }
            long at = gate;
            if (at < 0) return;
            Object v = U.getObjectVolatile(base, at);
            if (v == null || !Origin.foreign(v.getClass())) return;
            U.putObjectVolatile(base, at, null);
            Unbind.blame(v.getClass());
        } catch (Throwable ignored) {
        }
    }

    public static boolean security(Object sm) {
        try {
            Object base = GATE;
            long at = gate;
            if (at < 0 || base == null) {
                Field f = named(System.class, "security");
                if (f == null) return false;
                base = U.staticFieldBase(f);
                if (base == null) return false;
                at = U.staticFieldOffset(f);
                gate = at;
                GATE = base;
            }
            U.putObjectVolatile(base, at, sm);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Field[] fields(Class<?> c) {
        Map<Class<?>, Object> known = FIELDS;
        if (known != null && known.get(c) instanceof Shape s && s.mark == mark(c, s.fields)) return s.fields;
        Field[] f = NONE;
        try {
            f = OPEN != null ? (Field[]) OPEN.invoke(c, false) : c.getDeclaredFields();
        } catch (Throwable t) {
            try {
                f = c.getDeclaredFields();
            } catch (Throwable ignored) {
            }
        }
        if (f == null) f = new Field[0];
        if (known != null) known.put(c, new Shape(f, mark(c, f)));
        return f;
    }

    private record Shape(Field[] fields, long mark) {}

    private static final long SALT = System.nanoTime() | 1;

    private static long mark(Class<?> c, Field[] f) {
        long h = SALT ^ System.identityHashCode(c);
        for (Field x : f) h = h * 31 + System.identityHashCode(x);
        return h * 31 + f.length;
    }

    public static boolean isStatic(Field f) {
        return Modifier.isStatic(f.getModifiers());
    }

    private static Slot slot(Field f) {
        Map<Field, Object> known = SLOTS;
        if (known != null && known.get(f) instanceof Slot s && s.mark == mark(f, s)) return s;
        Slot s = measure(f);
        s = new Slot(s.base, s.offset, s.handle, mark(f, s));
        if (known != null) known.put(f, s);
        return s;
    }

    private static long mark(Field f, Slot s) {
        return ((SALT ^ f.hashCode()) * 31 + s.offset) * 31 + System.identityHashCode(s.base) * 31L + System.identityHashCode(s.handle);
    }

    private static Slot measure(Field k) {
        boolean st = isStatic(k);
        try {
            return new Slot(st ? U.staticFieldBase(k) : null, st ? U.staticFieldOffset(k) : U.objectFieldOffset(k), null, 0);
        } catch (Throwable t) {
            try {
                if (!st && OFFSET != null) return new Slot(null, (long) OFFSET.invoke(k), null, 0);
            } catch (Throwable ignored) {
            }
            try {
                return new Slot(null, -1, ALL.unreflectVarHandle(k), 0);
            } catch (Throwable x) {
                return new Slot(null, -1, null, 0);
            }
        }
    }

    public static Object get(Object o, Field f) {
        if (f == null || f.getType().isPrimitive() || !fits(o, f)) return null;
        Slot s = slot(f);
        try {
            if (s.offset >= 0) return U.getObjectVolatile(isStatic(f) ? s.base : o, s.offset);
            if (s.handle != null) return isStatic(f) ? s.handle.get() : s.handle.get(o);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean fits(Object o, Field f) { return isStatic(f) || f.getDeclaringClass().isInstance(o); }

    public static long number(Object o, Field f) {
        if (!fits(o, f) || f.getType() == boolean.class || f.getType() == char.class) return 0;
        Object v;
        if (f.getType().isPrimitive()) {
            Slot s = slot(f);
            Class<?> t = f.getType();
            try {
                if (s.offset >= 0) return t == long.class || t == double.class ? U.getLong(o, s.offset) : t == int.class || t == float.class ? U.getInt(o, s.offset) : 0;
                v = s.handle == null ? null : s.handle.get(o);
            } catch (Throwable x) {
                return 0;
            }
        } else {
            v = get(o, f);
        }
        return v instanceof Double || v instanceof Float ? Double.doubleToRawLongBits(((Number) v).doubleValue()) : v instanceof Number n ? n.longValue() : 0;
    }

    public static boolean put(Object o, Field f, Object v) {
        if (f == null || f.getType().isPrimitive() || !fits(o, f) || v != null && !f.getType().isInstance(v)) return false;
        Slot s = slot(f);
        if (s.offset < 0) return false;
        try {
            U.putObjectVolatile(isStatic(f) ? s.base : o, s.offset, v);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static Field typed(Class<?> c, Class<?> type) {
        for (; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : fields(c)) if (!isStatic(f) && f.getType() == type) return f;
        }
        return null;
    }

    public static Field named(Class<?> c, String... names) {
        for (Field f : fields(c)) for (String n : names) if (f.getName().equals(n)) return f;
        return null;
    }

    static sun.misc.Unsafe unsafe() { return U; }

    private static final int DEEP = 3, WIDE = 20000;

    private static void buried(Object from, List<Object> entries, java.util.Set<Object> found) {
        java.util.Map<Object, Integer> seen = new java.util.IdentityHashMap<>();
        java.util.ArrayDeque<Object> todo = new java.util.ArrayDeque<>();
        seen.put(from, 0);
        todo.add(from);
        for (Object o; (o = todo.poll()) != null && seen.size() < WIDE; ) {
            int depth = seen.get(o);
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : fields(c)) {
                    if (isStatic(f) || f.getType().isPrimitive()) continue;
                    Object v = get(o, f);
                    if (v == null) continue;
                    if (v instanceof Object[] a) {
                        if (a.length < WIDE) for (Object x : a) leaf(x, depth, entries, found, seen, todo);
                    } else if (v instanceof Map<?, ?> m && !Origin.foreign(v.getClass())) {
                        if (seen.putIfAbsent(v, depth + 1) == null) for (Object e : inside(m.entrySet())) {
                            if (e instanceof Map.Entry<?, ?> x && kept(x.getValue()) && found.add(x.getValue())) entries.add(new java.util.AbstractMap.SimpleImmutableEntry<>(x.getKey(), x.getValue()));
                        }
                    } else if (v instanceof Collection<?> k && !Origin.foreign(v.getClass())) {
                        if (seen.putIfAbsent(v, depth + 1) == null) for (Object x : inside(k)) leaf(x, depth, entries, found, seen, todo);
                    } else {
                        leaf(v, depth, entries, found, seen, todo);
                    }
                }
            }
        }
    }

    private static boolean kept(Object o) {
        return o instanceof net.minecraft.world.entity.Entity || o != null && o.getClass().getName().startsWith("net.minecraft.server.level.ChunkMap$");
    }

    private static void leaf(Object o, int depth, List<Object> entries, java.util.Set<Object> found, Map<Object, Integer> seen, java.util.ArrayDeque<Object> todo) {
        if (o == null || o instanceof Class || o instanceof Thread) return;
        if (kept(o)) {
            if (found.add(o)) entries.add(new java.util.AbstractMap.SimpleImmutableEntry<>(null, o));
        } else if (depth < DEEP && Origin.foreign(o.getClass()) && seen.putIfAbsent(o, depth + 1) == null) {
            todo.add(o);
        }
    }

    private static java.util.Set<Object> identity() { return java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()); }

    private static Object base(Object self, String name, MethodType type, Object... args) throws Throwable {
        Class<?> c = self.getClass();
        while (!c.getName().startsWith("java.") && !c.getName().startsWith("it.unimi.dsi.")) c = c.getSuperclass();
        if (c == Object.class) throw new NoSuchMethodException(name);
        Class<?> owner = c;
        MethodHandle h = BASE.get(owner.getName() + '#' + name + type);
        if (h == null) BASE.put(owner.getName() + '#' + name + type, h = ALL.findSpecial(owner, name, type, owner));
        List<Object> all = new ArrayList<>(args.length + 1);
        all.add(self);
        all.addAll(java.util.Arrays.asList(args));
        return h.invokeWithArguments(all);
    }

    private static Object ask(Object self, String name) throws Throwable {
        for (Class<?> c = self.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            if (!c.getName().startsWith("java.") && !c.getName().startsWith("it.unimi.dsi.")) continue;
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0 && !Modifier.isAbstract(m.getModifiers())) {
                    MethodHandle h = BASE.get(c.getName() + '#' + name + "()");
                    if (h == null) BASE.put(c.getName() + '#' + name + "()", h = ALL.unreflectSpecial(m, c));
                    return h.invoke(self);
                }
            }
        }
        throw new NoSuchMethodException(name);
    }

    public static Object[] entries(Map<?, ?> m) {
        if (Origin.foreign(m.getClass())) {
            List<Object> all = new ArrayList<>(java.util.Arrays.asList(shown(m)));
            java.util.Set<Object> found = identity();
            for (Object o : all) if (o instanceof Map.Entry<?, ?> e) found.add(e.getValue());
            buried(m, all, found);
            return all.toArray();
        }
        return shown(m);
    }

    private static Object[] shown(Map<?, ?> m) {
        if (Origin.foreign(m.getClass())) {
            for (String n : new String[]{"entrySet", "int2ObjectEntrySet", "long2ObjectEntrySet"}) {
                try {
                    if (ask(m, n) instanceof Collection<?> c) {
                        List<Object> l = new ArrayList<>();
                        for (Object o : c) l.add(o);
                        return l.toArray();
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        try {
            return inside(m.entrySet());
        } catch (Throwable t) {
            return new Object[0];
        }
    }

    public static Object[] inside(Collection<?> c) {
        Object[] seen = shown(c);
        if (!Origin.foreign(c.getClass())) return seen;
        java.util.Set<Object> found = identity();
        List<Object> all = new ArrayList<>(), more = new ArrayList<>();
        for (Object o : seen) {
            all.add(o);
            found.add(o);
        }
        buried(c, more, found);
        for (Object o : more) all.add(((Map.Entry<?, ?>) o).getValue());
        return all.toArray();
    }

    private static Object[] shown(Collection<?> c) {
        try {
            return (Object[]) base(c, "toArray", MethodType.methodType(Object[].class));
        } catch (Throwable t) {
            try {
                return c.toArray();
            } catch (Throwable x) {
                return new Object[0];
            }
        }
    }

    public static boolean drop(Collection<?> c, Predicate<Object> which) {
        try {
            c.removeIf(which);
        } catch (Throwable ignored) {
        }
        if (clean(c, which)) return true;
        try {
            base(c, "removeIf", MethodType.methodType(boolean.class, Predicate.class), which);
        } catch (Throwable ignored) {
        }
        if (clean(c, which)) return true;
        for (Class<?> k = c.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            for (Field f : fields(k)) {
                if (isStatic(f)) continue;
                Object v = get(c, f);
                if (v instanceof Collection<?> in && in != c && !clean(in, which)) drop(in, which);
            }
        }
        return clean(c, which) || Origin.foreign(c.getClass()) && scrub(c, which) && clean(c, which);
    }

    private static boolean scrub(Object from, Predicate<Object> which) {
        java.util.Set<Object> seen = identity();
        java.util.ArrayDeque<Object> todo = new java.util.ArrayDeque<>();
        seen.add(from);
        todo.add(from);
        boolean any = false;
        for (Object o; (o = todo.poll()) != null && seen.size() < 256; ) {
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : fields(c)) {
                    if (isStatic(f) || f.getType().isPrimitive()) continue;
                    Object v = get(o, f);
                    if (v == null || v instanceof Class || v instanceof Thread) continue;
                    if (kept(v)) {
                        if (which.test(v)) any |= put(o, f, null);
                    } else if (v instanceof Object[] a) {
                        for (int i = 0; i < a.length; i++) {
                            if (a[i] == null || !kept(a[i]) || !which.test(a[i])) continue;
                            a[i] = null;
                            any = true;
                        }
                    } else if (v instanceof Map<?, ?> m && !Origin.foreign(v.getClass())) {
                        for (Object e : inside(m.entrySet())) if (e instanceof Map.Entry<?, ?> x && kept(x.getValue()) && which.test(x.getValue())) any |= drop(m, x.getKey());
                    } else if (Origin.foreign(v.getClass()) && seen.add(v)) {
                        todo.add(v);
                    }
                }
            }
        }
        return any;
    }

    private static boolean clean(Collection<?> c, Predicate<Object> which) {
        for (Object o : inside(c)) if (which.test(o)) return false;
        return true;
    }

    public static boolean drop(Map<?, ?> m, Object key) {
        try {
            m.remove(key);
        } catch (Throwable ignored) {
        }
        MethodType object = MethodType.methodType(Object.class, Object.class);
        Class<?> small = key instanceof Integer ? int.class : key instanceof Long ? long.class : null;
        try {
            if (small != null) base(m, "remove", MethodType.methodType(Object.class, small), key);
        } catch (Throwable ignored) {
        }
        try {
            if (has(m, key)) base(m, "remove", object, key);
        } catch (Throwable ignored) {
        }
        return !has(m, key);
    }

    private static boolean has(Map<?, ?> m, Object key) {
        try {
            return (boolean) base(m, "containsKey", MethodType.methodType(boolean.class, Object.class), key);
        } catch (Throwable t) {
            try {
                return m.containsKey(key);
            } catch (Throwable x) {
                return true;
            }
        }
    }

    static void unregister(Object bus, Object o) throws Throwable {
        ALL.findVirtual(bus.getClass(), "unregister", MethodType.methodType(void.class, Object.class)).invoke(bus, o);
    }

    @Keep private static Field WATCHERS = typed(net.minecraft.server.level.ServerBossEvent.class, java.util.Set.class);
    @Keep private static Field MARK = typed(net.minecraft.world.BossEvent.class, java.util.UUID.class);
    @Keep private static Field SHOWN = named(net.minecraft.server.level.ServerBossEvent.class, "visible", "f_8298_");

    static void hush(net.minecraft.server.level.ServerBossEvent bar) {
        try {
            if (!Origin.foreign(bar.getClass())) {
                bar.removeAllPlayers();
                bar.setVisible(false);
                return;
            }
            Object[] who = get(bar, WATCHERS) instanceof Collection<?> c ? inside(c) : new Object[0];
            java.util.UUID id = (java.util.UUID) get(bar, MARK);
            put(bar, WATCHERS, new java.util.HashSet<>());
            if (SHOWN != null) U.putBoolean(bar, slot(SHOWN).offset(), false);
            for (Object o : who) if (o instanceof net.minecraft.server.level.ServerPlayer p) p.connection.send(net.minecraft.network.protocol.game.ClientboundBossEventPacket.createRemovePacket(id));
        } catch (Throwable ignored) {
        }
    }

    public static boolean started(Class<?> c) {
        try {
            return !U.shouldBeInitialized(c);
        } catch (Throwable t) {
            return false;
        }
    }

    public static Object targetOf(Thread t) {
        try {
            return ALL.findVarHandle(Thread.class, "target", Runnable.class).get(t);
        } catch (Throwable e) {
            Field f = named(Thread.class, "target");
            return f == null ? null : get(t, f);
        }
    }

    public static List<Class<?>> classes(ClassLoader cl) {
        List<Class<?>> out = new ArrayList<>();
        try {
            Object v = ALL.findVarHandle(ClassLoader.class, "classes", ArrayList.class).get(cl);
            if (v instanceof Collection<?> c) {
                for (Object o : c.toArray()) if (o instanceof Class<?> k) out.add(k);
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
