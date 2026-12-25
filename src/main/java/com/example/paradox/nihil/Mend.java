package com.example.paradox.nihil;

import net.minecraft.server.MinecraftServer;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;

public final class Mend {
    public static final String PLACE = "paradox$kept";

    private static final class Kept {
        Object[] base = new Object[0], value = new Object[0];
        long[] offset = new long[0];
        int classes;
        volatile Object server;
        volatile long[] being;
        volatile int[] settings;
    }

    @Keep private static int[] FIRST;

    public static void first(int[] v) {
        if (FIRST == null && Origin.calledByUs()) FIRST = v.clone();
    }

    private Mend() {}

    private static sun.misc.Unsafe unsafe() throws ReflectiveOperationException {
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return (sun.misc.Unsafe) f.get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (Raw.unsafe() == null) throw e;
            return Raw.unsafe();
        }
    }

    private static Field spot() {
        try {
            return MinecraftServer.class.getDeclaredField(PLACE);
        } catch (ReflectiveOperationException e) {
            return Raw.named(MinecraftServer.class, PLACE);
        }
    }

    public static Object[] tend(Object[] mine) {
        try {
            sun.misc.Unsafe u = mine == null ? unsafe() : (sun.misc.Unsafe) mine[0];
            if (mine == null) {
                Kept k = kept(u, true);
                if (k == null) return null;
                Field f = spot();
                Kept own = new Kept();
                own.base = k.base.clone();
                own.value = k.value.clone();
                own.offset = k.offset.clone();
                mine = new Object[]{u, own, u.staticFieldBase(f), u.staticFieldOffset(f), 0};
            }
            Kept own = (Kept) mine[1];
            Object now = u.getObjectVolatile(mine[2], (Long) mine[3]);
            Kept k = now instanceof Kept x ? x : new Kept();
            if (k != now) u.putObjectVolatile(mine[2], (Long) mine[3], k);
            for (int i = 0; i < own.offset.length; i++) {
                if (u.getObjectVolatile(own.base[i], own.offset[i]) != own.value[i]) u.putObjectVolatile(own.base[i], own.offset[i], own.value[i]);
            }
            k.base = own.base.clone();
            k.value = own.value.clone();
            k.offset = own.offset.clone();
            if (own.server == null) own.server = k.server;
            k.server = own.server;
            int[] set = k.settings;
            if (own.settings == null) own.settings = set != null ? set.clone() : com.example.paradox.Settings.now();
            if (own.settings != null) k.settings = own.settings.clone();
            int n = (Integer) mine[4];
            if (n % 50 == 0) learn(u, own);
            mine[4] = n + 1;
            return mine;
        } catch (Throwable t) {
            return mine;
        }
    }

    private static Kept kept(sun.misc.Unsafe u, boolean make) {
        try {
            Field f = spot();
            Object b = u.staticFieldBase(f);
            long o = u.staticFieldOffset(f);
            Object v = u.getObjectVolatile(b, o);
            if (v == null && make) u.putObjectVolatile(b, o, v = new Kept());
            return (Kept) v;
        } catch (Throwable t) {
            return null;
        }
    }

    public static void restore() {
        try {
            sun.misc.Unsafe u = unsafe();
            Kept k = kept(u, true);
            if (k == null) return;
            Object[] base = k.base.clone(), value = k.value.clone();
            long[] offset = k.offset.clone();
            if (base.length != value.length || base.length != offset.length) return;
            for (int i = 0; i < value.length; i++) {
                if (value[i] == null || !(base[i] instanceof Class<?>)) continue;
                if (u.getObjectVolatile(base[i], offset[i]) != value[i]) u.putObjectVolatile(base[i], offset[i], value[i]);
            }
            if (k.classes == 0) learn(u, k);
        } catch (Throwable t) {
            Voice.say("[Paradox] could not mend: " + t);
        }
    }

    private static void learn(sun.misc.Unsafe u, Kept k) {
        if (!Origin.calledByUs()) return;
        List<Class<?>> all = Raw.classes(Mend.class.getClassLoader());
        if (all.size() == k.classes) return;
        java.util.ArrayList<Object> base = new java.util.ArrayList<>(java.util.Arrays.asList(k.base)), value = new java.util.ArrayList<>(java.util.Arrays.asList(k.value));
        java.util.ArrayList<Long> offset = new java.util.ArrayList<>();
        for (long o : k.offset) offset.add(o);
        int waiting = 0;
        for (Class<?> c : all) {
            if (!c.getName().startsWith("com.example.paradox.")) continue;
            if (u.shouldBeInitialized(c)) {
                if (!c.isInterface() && !c.getName().contains(".mixin.")) waiting++;
                continue;
            }
            for (Field f : Raw.fields(c)) {
                if (!Modifier.isStatic(f.getModifiers()) || !Modifier.isFinal(f.getModifiers()) && !f.isAnnotationPresent(Keep.class) || f.getType().isPrimitive()) continue;
                Object b = u.staticFieldBase(f), v = u.getObjectVolatile(b, u.staticFieldOffset(f));
                boolean noted = false;
                for (int i = 0; i < base.size() && !noted; i++) noted = base.get(i) == b && offset.get(i) == u.staticFieldOffset(f);
                if (noted || v == null) continue;
                base.add(b);
                offset.add(u.staticFieldOffset(f));
                value.add(v);
            }
        }
        long[] o = new long[offset.size()];
        for (int i = 0; i < o.length; i++) o[i] = offset.get(i);
        k.base = base.toArray();
        k.value = value.toArray();
        k.offset = o;
        k.classes = waiting == 0 ? all.size() : -1;
    }

    public static void being(long[] v) {
        if (!Origin.calledByUs()) return;
        try {
            Kept k = kept(unsafe(), true);
            if (k != null) k.being = v.clone();
        } catch (Throwable ignored) {
        }
    }

    public static long[] being() {
        if (!Origin.calledByUs()) return null;
        try {
            Kept k = kept(unsafe(), false);
            return k == null || k.being == null ? null : k.being.clone();
        } catch (Throwable t) {
            return null;
        }
    }

    public static void server(Object s) {
        if (!Origin.calledByUs()) return;
        try {
            Kept k = kept(unsafe(), true);
            if (k != null) k.server = s;
        } catch (Throwable ignored) {
        }
    }

    public static Object server() {
        if (!Origin.calledByUs()) return null;
        try {
            Kept k = kept(unsafe(), false);
            return k == null ? null : k.server;
        } catch (Throwable t) {
            return null;
        }
    }

    public static int[] settings(int[] now) {
        try {
            Kept k = kept(unsafe(), true);
            if (k == null) return now;
            if (k.settings == null) return FIRST == null ? now : FIRST.clone();
            return k.settings.clone();
        } catch (Throwable t) {
            return now;
        }
    }
}
