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
                mine = new Object[]{u, k, u.staticFieldBase(f), u.staticFieldOffset(f), k.base, k.value, k.offset, null, null, 0};
            }
            Kept k = (Kept) mine[1];
            u.putObjectVolatile(mine[2], (Long) mine[3], k);
            Object[] base = (Object[]) mine[4], value = (Object[]) mine[5];
            long[] offset = (long[]) mine[6];
            for (int i = 0; i < offset.length; i++) if (u.getObjectVolatile(base[i], offset[i]) != value[i]) u.putObjectVolatile(base[i], offset[i], value[i]);
            k.base = base.clone();
            k.value = value.clone();
            k.offset = offset.clone();
            if (mine[7] == null && k.server != null) mine[7] = k.server;
            k.server = mine[7];
            if (mine[8] == null && k.settings != null) mine[8] = k.settings.clone();
            if (mine[8] != null) k.settings = ((int[]) mine[8]).clone();
            int n = (Integer) mine[9];
            if (n % 50 == 0) {
                learn(u, k);
                mine[4] = k.base.clone();
                mine[5] = k.value.clone();
                mine[6] = k.offset.clone();
            }
            mine[9] = n + 1;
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
            for (int i = 0; i < k.value.length; i++) {
                if (u.getObjectVolatile(k.base[i], k.offset[i]) != k.value[i]) u.putObjectVolatile(k.base[i], k.offset[i], k.value[i]);
            }
            if (k.classes == 0) learn(u, k);
        } catch (Throwable t) {
            System.err.println("[Paradox] could not mend: " + t);
        }
    }

    private static void learn(sun.misc.Unsafe u, Kept k) {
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
        try {
            Kept k = kept(unsafe(), true);
            if (k != null) k.being = v.clone();
        } catch (Throwable ignored) {
        }
    }

    public static long[] being() {
        try {
            Kept k = kept(unsafe(), false);
            return k == null || k.being == null ? null : k.being.clone();
        } catch (Throwable t) {
            return null;
        }
    }

    public static void server(Object s) {
        try {
            Kept k = kept(unsafe(), true);
            if (k != null) k.server = s;
        } catch (Throwable ignored) {
        }
    }

    public static Object server() {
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
            if (k.settings == null) k.settings = now.clone();
            return k.settings.clone();
        } catch (Throwable t) {
            return now;
        }
    }
}
