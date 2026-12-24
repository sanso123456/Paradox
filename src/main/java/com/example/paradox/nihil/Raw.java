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
    @Keep private static Field[] NONE = new Field[0];
    @Keep private static Map<Class<?>, Field[]> FIELDS = new ConcurrentHashMap<>();
    @Keep private static Map<Field, Slot> SLOTS = new ConcurrentHashMap<>();
    @Keep private static Map<String, MethodHandle> BASE = new ConcurrentHashMap<>();

    private record Slot(Object base, long offset, VarHandle handle) {}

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
    }

    private Raw() {}

    public static Field[] fields(Class<?> c) {
        return FIELDS.computeIfAbsent(c, k -> {
            try {
                return k.getDeclaredFields();
            } catch (Throwable t) {
                return NONE;
            }
        });
    }

    public static boolean isStatic(Field f) {
        return Modifier.isStatic(f.getModifiers());
    }

    private static Slot slot(Field f) {
        return SLOTS.computeIfAbsent(f, k -> {
            boolean st = isStatic(k);
            try {
                return new Slot(st ? U.staticFieldBase(k) : null, st ? U.staticFieldOffset(k) : U.objectFieldOffset(k), null);
            } catch (Throwable t) {
                try {
                    return new Slot(null, -1, ALL.unreflectVarHandle(k));
                } catch (Throwable x) {
                    return new Slot(null, -1, null);
                }
            }
        });
    }

    public static Object get(Object o, Field f) {
        if (f == null || f.getType().isPrimitive()) return null;
        Slot s = slot(f);
        try {
            if (s.offset >= 0) return U.getObjectVolatile(isStatic(f) ? s.base : o, s.offset);
            if (s.handle != null) return isStatic(f) ? s.handle.get() : s.handle.get(o);
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static long number(Object o, Field f) {
        if (f.getType() == boolean.class || f.getType() == char.class) return 0;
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
        if (f == null || f.getType().isPrimitive() || v != null && !f.getType().isInstance(v)) return false;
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
        return inside(m.entrySet());
    }

    public static Object[] inside(Collection<?> c) {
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
        return clean(c, which);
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
            return m.containsKey(key);
        }
    }

    static void unregister(Object bus, Object o) throws Throwable {
        ALL.findVirtual(bus.getClass(), "unregister", MethodType.methodType(void.class, Object.class)).invoke(bus, o);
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
                synchronized (v) {
                    for (Object o : c.toArray()) if (o instanceof Class<?> k) out.add(k);
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
