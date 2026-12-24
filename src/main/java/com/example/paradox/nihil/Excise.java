package com.example.paradox.nihil;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public final class Excise {
    private static final String[] ROOMS = {
            "net.minecraft.world.level.entity.", "net.minecraft.util.ClassInstanceMultiMap",
            "net.minecraft.server.level.ServerChunkCache", "net.minecraft.server.level.ChunkMap"};

    private final Predicate<Entity> which;
    private final Set<UUID> ids;
    private final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Deque<Object> todo = new ArrayDeque<>();
    private int cut;

    private Excise(Predicate<Entity> which, Set<UUID> ids) {
        this.which = which;
        this.ids = ids;
    }

    public static Set<Entity> everyone(Object level) {
        Set<Entity> all = Collections.newSetFromMap(new IdentityHashMap<>());
        new Excise(e -> {
            all.add(e);
            return false;
        }, Set.of()).run(level);
        return all;
    }

    public static int cut(Object level, Predicate<Entity> which, Set<UUID> ids) {
        Excise x = new Excise(which, ids);
        x.run(level);
        return x.cut;
    }

    private static boolean room(Object o) {
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (String r : ROOMS) if (c.getName().startsWith(r)) return true;
        }
        return false;
    }

    private void run(Object level) {
        seen.add(level);
        for (Class<?> c = level.getClass(); c != null && !c.getName().equals("net.minecraft.world.level.Level"); c = c.getSuperclass()) {
            open(level, c);
        }
        for (Object o; (o = todo.poll()) != null; ) {
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) open(o, c);
        }
    }

    private void open(Object owner, Class<?> c) {
        for (Field f : Raw.fields(c)) {
            if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
            look(owner, f, Raw.get(owner, f));
        }
    }

    private void look(Object owner, Field f, Object v) {
        if (v == null || v instanceof Entity) return;
        if (v instanceof Map<?, ?> m) {
            if (seen.add(v)) map(owner, f, m);
        } else if (room(v)) {
            if (seen.add(v)) todo.add(v);
        } else if (v instanceof Collection<?> c && !v.getClass().getName().startsWith("it.unimi.dsi.fastutil.longs.")) {
            if (seen.add(v)) list(owner, f, c);
        }
    }

    private boolean hit(Object v) {
        if (v instanceof Entity e) return which.test(e);
        if (v instanceof UUID u) return ids.contains(u);
        if (v == null || !v.getClass().getName().startsWith("net.minecraft.server.level.ChunkMap$")) return false;
        for (Field f : Raw.fields(v.getClass())) {
            if (!Raw.isStatic(f) && f.getType() == Entity.class && Raw.get(v, f) instanceof Entity e) return which.test(e);
        }
        return false;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void map(Object owner, Field f, Map m) {
        List<Object> gone = new ArrayList<>();
        Map rest = m instanceof Int2ObjectMap ? new Int2ObjectLinkedOpenHashMap()
                : m instanceof Long2ObjectMap ? new Long2ObjectOpenHashMap() : new LinkedHashMap();
        try {
            for (Object x : Raw.entries(m)) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) x;
                Object k = e.getKey(), v = e.getValue();
                if (hit(v) || hit(k)) {
                    gone.add(k);
                    continue;
                }
                rest.put(k, v);
                look(null, null, v);
            }
        } catch (Throwable t) {
            return;
        }
        if (gone.isEmpty()) return;
        cut += gone.size();
        boolean left = false;
        for (Object k : gone) left |= !Raw.drop(m, k);
        if ((left || Origin.foreign(m.getClass())) && owner != null) Raw.put(owner, f, rest);
    }

    private void list(Object owner, Field f, Collection<?> c) {
        List<Object> rest = new ArrayList<>();
        int n = 0;
        for (Object o : Raw.inside(c)) {
            if (hit(o)) n++;
            else rest.add(o);
        }
        if (n == 0) return;
        cut += n;
        if (Raw.drop(c, this::hit) && !Origin.foreign(c.getClass()) || owner == null) return;
        if (!Raw.put(owner, f, rest)) Raw.put(owner, f, new LinkedHashSet<>(rest));
    }
}
