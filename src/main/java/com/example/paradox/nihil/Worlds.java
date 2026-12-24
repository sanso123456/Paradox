package com.example.paradox.nihil;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

public final class Worlds {
    @Keep private static Field THREAD = Raw.typed(MinecraftServer.class, Thread.class);

    private Worlds() {}

    public static Set<ServerLevel> of(MinecraftServer server) {
        Set<ServerLevel> all = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Class<?> c = server.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(server, f);
                if (v instanceof Map<?, ?> m && m.size() < 1000) {
                    for (Object e : Raw.entries(m)) if (e instanceof Map.Entry<?, ?> x && x.getValue() instanceof ServerLevel l) all.add(l);
                } else if (v instanceof Collection<?> k && k.size() < 1000) {
                    for (Object o : Raw.inside(k)) if (o instanceof ServerLevel l) all.add(l);
                }
            }
        }
        try {
            server.getAllLevels().forEach(all::add);
        } catch (Throwable ignored) {
        }
        return all;
    }

    public static boolean ours(MinecraftServer server) {
        return !(Raw.get(server, THREAD) instanceof Thread t) || t == Thread.currentThread() || Thread.currentThread().getName().equals("Server thread");
    }
}
