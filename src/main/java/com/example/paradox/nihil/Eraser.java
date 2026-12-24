package com.example.paradox.nihil;

import com.example.paradox.net.ErasePacket;
import com.example.paradox.net.Wire;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.level.entity.EntityInLevelCallback;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.entity.PartEntity;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Eraser {
    private static final int RECENT = 200, GRUDGE = 1200, LIMIT = 5, KIN = 256;
    @Keep private static Field REMOVED = Raw.typed(Entity.class, Entity.RemovalReason.class);
    @Keep private static Field CALLBACK = Raw.typed(Entity.class, EntityInLevelCallback.class);
    @Keep private static Field VEHICLE = Raw.named(Entity.class, "vehicle", "f_19824_");
    @Keep private static Field FIGHT = Raw.typed(ServerLevel.class, EndDragonFight.class);

    @Keep private static Map<Class<?>, int[]> LATELY = Collections.synchronizedMap(new HashMap<>());
    @Keep private static Map<String, int[]> RETURNS = Collections.synchronizedMap(new HashMap<>());
    @Keep private static Set<Integer> SPARED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    @Keep private static Set<Integer> INVITED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static volatile Set<UUID> living = Set.of();
    private static volatile int clock;
    private static volatile boolean unbind;

    private Eraser() {}

    public static void erase(ServerLevel level, Collection<Entity> who) {
        Set<Entity> exact = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Entity e : who) if (!Nonbeing.exempt(e)) exact.add(e);
        if (exact.isEmpty()) return;
        kin(exact);
        List<ServerPlayer> players = level.getServer().getPlayerList().getPlayers();
        Set<UUID> ids = new HashSet<>();
        int[] net = new int[exact.size()];
        List<ErasePacket.Trace> traces = new ArrayList<>();
        int n = 0;
        for (Entity e : exact) {
            boolean vanilla = Nonbeing.vanilla(e.getClass());
            if (vanilla) farewell(level, e);
            else if (!(e instanceof PartEntity)) {
                try {
                    noted(e);
                } catch (Throwable t) {
                    com.example.paradox.core.Threshold.report(t);
                }
            }
            Vec3 at = Nonbeing.place(e);
            float w = 0.6F, h = 1.0F;
            net[n] = Nonbeing.net(e);
            try {
                w = e.getBbWidth();
                h = e.getBbHeight();
            } catch (Throwable ignored) {
            }
            UUID id = Nonbeing.id(e);
            boolean person = false;
            for (ServerPlayer p : players) {
                person |= p.getUUID().equals(id);
                if (Raw.get(p, VEHICLE) == e) {
                    try {
                        p.stopRiding();
                    } catch (Throwable ignored) {
                    }
                    if (Raw.get(p, VEHICLE) == e) Raw.put(p, VEHICLE, null);
                }
            }
            Nonbeing.add(e);
            if (person) {
                id = null;
            }
            if (id != null) ids.add(id);
            traces.add(new ErasePacket.Trace(net[n], id, at.x, at.y, at.z, w, h));
            n++;
        }
        Excise.cut(level, exact::contains, ids);
        for (Entity e : exact) untie(e);
        try {
            ClientboundRemoveEntitiesPacket packet = new ClientboundRemoveEntitiesPacket(net);
            for (ServerPlayer p : players) {
                if (p.serverLevel() == level) p.connection.send(packet);
            }
            for (int i = 0; i < traces.size(); i += 512) Wire.erased(level, traces.subList(i, Math.min(traces.size(), i + 512)));
        } catch (Throwable t) {
            com.example.paradox.core.Threshold.report(t);
        }
    }

    private static void kin(Set<Entity> all) {
        Deque<Entity> todo = new ArrayDeque<>(all);
        int more = 0;
        for (Entity e; (e = todo.poll()) != null && more < KIN; ) {
            List<Entity> tied = new ArrayList<>();
            try {
                if (e.getParts() != null) tied.addAll(Arrays.asList(e.getParts()));
            } catch (Throwable ignored) {
            }
            if (e instanceof PartEntity<?> part) tied.add(part.getParent());
            if (Origin.foreign(e.getClass()) && boss(e)) {
                String family = Origin.family(e.getClass());
                for (Class<?> c = e.getClass(); Origin.foreign(c); c = c.getSuperclass()) {
                    for (Field f : Raw.fields(c)) {
                        if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                        Object v = Raw.get(e, f);
                        if (v instanceof Entity) own(v, family, tied);
                        else if (v instanceof Collection<?> k && k.size() < KIN) for (Object o : Raw.inside(k)) own(o, family, tied);
                        else if (v instanceof Object[] a && a.length < KIN) for (Object o : a) own(o, family, tied);
                    }
                }
            }
            for (Entity t : tied) {
                if (t == null || Nonbeing.exempt(t) || !all.add(t)) continue;
                todo.add(t);
                more++;
            }
        }
    }

    private static void own(Object o, String family, List<Entity> to) {
        if (o instanceof Entity x && Origin.foreign(x.getClass()) && Origin.family(x.getClass()).equals(family)) to.add(x);
    }

    public static boolean boss(Entity e) {
        for (Class<?> c = e.getClass(); Origin.foreign(c); c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                if (ServerBossEvent.class.isAssignableFrom(f.getType()) || Raw.get(e, f) instanceof ServerBossEvent) return true;
            }
        }
        return false;
    }

    private static void noted(Entity e) {
        if (Nonbeing.test(e) || INVITED.remove(System.identityHashCode(e))) return;
        int[] l = LATELY.get(e.getClass()), f = RETURNS.get(Origin.family(e.getClass()));
        boolean kin = l == null && e.getClass().isHidden();
        if ((l != null && clock - l[0] <= RECENT || kin || f != null && clock - f[0] <= RECENT) && e.tickCount < 10) back(e);
        LATELY.computeIfAbsent(e.getClass(), k -> new int[2])[0] = clock;
    }

    private static void farewell(ServerLevel level, Entity e) {
        try {
            if (e instanceof EnderDragon d && Raw.get(level, FIGHT) instanceof EndDragonFight fight) fight.setDragonKilled(d);
            e.ejectPassengers();
            e.stopRiding();
        } catch (Throwable ignored) {
        }
    }

    private static void untie(Entity e) {
        Raw.put(e, CALLBACK, EntityInLevelCallback.NULL);
        Raw.put(e, REMOVED, Entity.RemovalReason.DISCARDED);
        for (Class<?> c = e.getClass(); c != null && c != Entity.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(e, f);
                if (v instanceof ServerBossEvent bar) {
                    try {
                        bar.removeAllPlayers();
                        bar.setVisible(false);
                    } catch (Throwable ignored) {
                    }
                } else if (Origin.foreign(c)) {
                    Unbind.still(v);
                }
            }
        }
        if (!Origin.foreign(e.getClass())) return;
        try {
            Raw.unregister(MinecraftForge.EVENT_BUS, e);
        } catch (Throwable ignored) {
        }
    }

    public static boolean refuses(Object o, boolean loaded) {
        if (!(o instanceof Entity e) || Nonbeing.exempt(e)) return false;
        boolean kept = loaded && !Origin.foreignCall();
        if (Nonbeing.test(e)) {
            if (!kept) back(e);
            return true;
        }
        if (!Origin.foreign(e.getClass()) || !(e instanceof LivingEntity)) return false;
        int[] l = LATELY.get(e.getClass());
        if (l == null || clock - l[0] > (boss(e) && Origin.foreignCall() ? GRUDGE : RECENT)) return false;
        if (kept || invited()) {
            INVITED.add(System.identityHashCode(e));
            return false;
        }
        back(e);
        return true;
    }

    public static void back(Entity e) {
        if (!Origin.foreign(e.getClass())) return;
        int[] l = LATELY.computeIfAbsent(e.getClass(), k -> new int[2]);
        l[0] = clock;
        if (++l[1] == 2) Nonbeing.kind(e);
        if (l[1] >= 2) {
            Unbind.blame(e.getClass());
            unbind = true;
        }
        int[] f = RETURNS.computeIfAbsent(Origin.family(e.getClass()), k -> new int[2]);
        if (clock - f[0] > GRUDGE) f[1] = 0;
        f[0] = clock;
        if (++f[1] == LIMIT) {
            Fence.seal(e.getClass());
            Nonbeing.family(e.getClass());
            Unbind.blame(e.getClass());
            int n = Unbind.silence();
            System.out.println("[Paradox] " + Origin.family(e.getClass()) + " would not stop; refused as a whole, " + n + " listener(s) silenced");
        }
    }

    private static boolean invited() {
        return StackWalker.getInstance().walk(s -> s.limit(64).map(StackWalker.StackFrame::getClassName).anyMatch(n ->
                n.startsWith("net.minecraft.world.level.NaturalSpawner") || n.startsWith("net.minecraft.world.level.BaseSpawner")
                        || n.startsWith("net.minecraft.world.level.levelgen.") || n.startsWith("net.minecraft.world.level.chunk.")
                        || n.startsWith("net.minecraft.server.commands.") || n.startsWith("net.minecraft.world.item.")));
    }

    public static void tick(MinecraftServer server, boolean active, boolean plain) {
        clock++;
        if (!active) return;
        if (clock % 5 != 0) return;
        boolean now = unbind, full = clock % 20 == 0;
        if (!now && !full && !Nonbeing.active()) return;
        if (now) unbind = false;
        Set<UUID> known = new HashSet<>();
        List<Object> saved = new ArrayList<>(), holders = new ArrayList<>();
        holders.add(server);
        holders.add(MinecraftForge.EVENT_BUS);
        for (ServerLevel l : Worlds.of(server)) {
            List<Entity> fled = new ArrayList<>();
            for (Entity e : Excise.everyone(l)) {
                if (Nonbeing.test(e)) fled.add(e);
                else known.add(Nonbeing.id(e));
            }
            if (!fled.isEmpty()) erase(l, fled);
            saved.add(l.getDataStorage());
            holders.add(l);
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            known.add(p.getUUID());
            holders.add(p);
        }
        living = known;
        if (!now && !(plain && full)) return;
        Unbind u = Unbind.run(now ? 40 : 10, plain, known, saved, holders);
        if (!u.found.isEmpty()) System.out.println("[Paradox] " + u.found.size() + " being(s) that were not entities are gone");
    }

    public static boolean spared(Entity e) {
        return !SPARED.isEmpty() && SPARED.contains(System.identityHashCode(e));
    }

    public static boolean kill(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Set<Entity> before = Excise.everyone(level);
        try {
            p.removeAllEffects();
            p.setAbsorptionAmount(0);
            p.setInvulnerable(false);
            p.invulnerableTime = 0;
            p.kill();
            if (!p.isDeadOrDying()) p.hurt(level.damageSources().generic(), Float.MAX_VALUE);
            if (!p.isDeadOrDying()) {
                p.setHealth(0);
                if (p.isDeadOrDying()) p.die(level.damageSources().generic());
            }
        } catch (Throwable ignored) {
        }
        for (Entity e : Excise.everyone(level)) if (!before.contains(e) && e instanceof ItemEntity && Origin.vanilla(e.getClass())) SPARED.add(System.identityHashCode(e));
        return p.isDeadOrDying();
    }

    public static void clear() {
        if (!Origin.calledBy(com.example.paradox.being.Presence.class)) return;
        LATELY.clear();
        RETURNS.clear();
        SPARED.clear();
        INVITED.clear();
        unbind = false;
        Nonbeing.clear();
        Veil.clear();
        Unbind.forget();
    }
}
