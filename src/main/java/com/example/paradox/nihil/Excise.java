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
    private final Map<Object, Integer> wild = new IdentityHashMap<>();
    private Object home;
    private boolean strange;

    private interface Put {
        boolean put(Object v);
    }

    private Excise(Predicate<Entity> which, Set<UUID> ids) {
        this.which = which;
        this.ids = ids;
    }

    @Keep private static java.lang.reflect.Field MANAGER = Raw.typed(net.minecraft.server.level.ServerLevel.class, net.minecraft.world.level.entity.PersistentEntitySectionManager.class);
    @Keep private static java.lang.reflect.Field STORE = Raw.typed(net.minecraft.world.level.entity.PersistentEntitySectionManager.class, net.minecraft.world.level.entity.EntitySectionStorage.class);
    @Keep private static java.lang.reflect.Field SECTIONS = Raw.typed(net.minecraft.world.level.entity.EntitySectionStorage.class, it.unimi.dsi.fastutil.longs.Long2ObjectMap.class);
    @Keep private static java.lang.reflect.Field CONTENT = Raw.typed(net.minecraft.world.level.entity.EntitySection.class, net.minecraft.util.ClassInstanceMultiMap.class);

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean admit(Object level, Entity e) {
        if (!Origin.calledByUs()) return false;
        try {
            return ((net.minecraft.world.level.entity.PersistentEntitySectionManager) Raw.get(level, MANAGER)).addNewEntityWithoutEvent(e);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean lies(Object level, Entity e, net.minecraft.world.phys.Vec3 at) {
        try {
            if (Raw.get(Raw.get(Raw.get(level, MANAGER), STORE), SECTIONS) instanceof it.unimi.dsi.fastutil.longs.Long2ObjectMap<?> all) {
                Object s = all.get(net.minecraft.core.SectionPos.asLong(net.minecraft.core.BlockPos.containing(at)));
                if (s == null) return true;
                if (Raw.get(s, CONTENT) instanceof java.util.Collection<?> in) {
                    for (Object o : Raw.inside(in)) if (o == e) return false;
                    for (Object o : in) if (o == e) return false;
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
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
        if (!Origin.calledByUs()) return 0;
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
        home = level;
        seen.add(level);
        for (Class<?> c = level.getClass(); c != null && !c.getName().equals("net.minecraft.world.level.Level"); c = c.getSuperclass()) {
            open(level, c);
        }
        for (Object o; (o = todo.poll()) != null; ) {
            strange = wild.containsKey(o);
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) open(o, c);
        }
    }

    private void open(Object owner, Class<?> c) {
        for (Field f : Raw.fields(c)) {
            if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
            Object v = Raw.get(owner, f);
            look(x -> Raw.put(owner, f, x), v);
            if (v == null || seen.contains(v) || v instanceof Entity || !Origin.foreign(v.getClass()) || v instanceof Class || v instanceof Thread) continue;
            if (!Origin.foreign(c) && (Origin.foreign(f.getType()) || f.getType() == Object.class)) continue;
            int depth = wild.getOrDefault(owner, 0);
            if (depth >= 3 || wild.size() > 4096) continue;
            seen.add(v);
            wild.put(v, depth + 1);
            todo.add(v);
        }
    }

    private void look(Put put, Object v) {
        if (v == null || v instanceof Entity) return;
        if (v instanceof Map<?, ?> m) {
            if (seen.add(v)) map(put, m);
        } else if (room(v)) {
            if (seen.add(v)) todo.add(v);
        } else if (v instanceof Collection<?> c && !v.getClass().getName().startsWith("it.unimi.dsi.fastutil.longs.")) {
            if (seen.add(v)) list(put, c);
        }
    }

    @Keep private static Field LEVEL = Raw.typed(Entity.class, net.minecraft.world.level.Level.class);

    private boolean hit(Object v) {
        if (v instanceof Entity e) return !(strange && LEVEL != null && Raw.get(e, LEVEL) != home) && which.test(e);
        if (v instanceof UUID u) return ids.contains(u);
        if (v == null || !v.getClass().getName().startsWith("net.minecraft.server.level.ChunkMap$")) return false;
        for (Field f : Raw.fields(v.getClass())) {
            if (!Raw.isStatic(f) && f.getType() == Entity.class && Raw.get(v, f) instanceof Entity e) return which.test(e);
        }
        return false;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private void map(Put put, Map m) {
        List<Object> gone = new ArrayList<>();
        boolean bare = false;
        Map rest = m instanceof Int2ObjectMap ? new Int2ObjectLinkedOpenHashMap()
                : m instanceof Long2ObjectMap ? new Long2ObjectOpenHashMap() : new LinkedHashMap();
        try {
            for (Object x : Raw.entries(m)) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) x;
                Object k = e.getKey(), v = e.getValue();
                if (hit(v) || hit(k)) {
                    if (k == null) bare = true;
                    else gone.add(k);
                    continue;
                }
                if (k == null) continue;
                rest.put(k, v);
                look(n -> {
                    rest.put(k, n);
                    try {
                        m.put(k, n);
                    } catch (Throwable ignored) {
                    }
                    return m.get(k) == n || put != null && put.put(rest);
                }, v);
            }
        } catch (Throwable t) {
            return;
        }
        if (gone.isEmpty() && !bare) return;
        cut += gone.size();
        boolean left = bare;
        for (Object k : gone) left |= !Raw.drop(m, k);
        if ((left || Origin.foreign(m.getClass())) && put != null) put.put(rest);
    }

    private void list(Put put, Collection<?> c) {
        List<Object> rest = new ArrayList<>();
        int n = 0;
        for (Object o : Raw.inside(c)) {
            if (hit(o)) n++;
            else rest.add(o);
        }
        if (n == 0) return;
        cut += n;
        if (Raw.drop(c, this::hit) && !Origin.foreign(c.getClass()) || put == null) return;
        if (!put.put(rest)) put.put(new LinkedHashSet<>(rest));
    }
}
