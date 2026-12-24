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

    @Keep private static Map<Integer, Shape> NEW = new ConcurrentHashMap<>();

    private Form() {}

    private static long read(Object o) {
        sun.misc.Unsafe u = Raw.unsafe();
        return SHORT ? u.getInt(o, WORD) : u.getLong(o, WORD);
    }

    public static void learn(MinecraftServer server, ServerLevel level) {
        if (!Origin.calledBy(Presence.class)) return;
        note(server);
        note(server.getPlayerList());
        note(level);
        for (Class<?> c = ServerLevel.class; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Class<?> t = f.getType();
                if (t == net.minecraft.world.level.entity.EntityTickList.class || t == net.minecraft.world.level.entity.PersistentEntitySectionManager.class) note(Raw.get(level, f));
            }
        }
    }

    private static void note(Object o) {
        if (o != null) NEW.computeIfAbsent(System.identityHashCode(o), k -> new Shape(o));
    }

    public static Object[] hold(Object[] mine) {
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
                sun.misc.Unsafe u = Raw.unsafe();
                if (SHORT) u.putIntVolatile(s.it, WORD, (int) s.word);
                else u.putLongVolatile(s.it, WORD, s.word);
                Unbind.blame(now);
            }
            return all.toArray();
        } catch (Throwable t) {
            return mine;
        }
    }

    public static void forget() {
        if (Origin.calledBy(Presence.class)) NEW.clear();
    }
}
