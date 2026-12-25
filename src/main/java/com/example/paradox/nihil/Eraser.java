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
    @Keep public static Field HOME = Raw.typed(Entity.class, net.minecraft.world.level.Level.class);
    @Keep private static Field SIZE = Raw.typed(Entity.class, net.minecraft.world.entity.EntityDimensions.class);
    @Keep private static Field PARENT = Raw.typed(PartEntity.class, Entity.class);
    @Keep private static Field FIGHT = Raw.typed(ServerLevel.class, EndDragonFight.class);

    @Keep private static Map<Class<?>, int[]> LATELY = new java.util.concurrent.ConcurrentHashMap<>();
    @Keep private static Map<String, int[]> RETURNS = new java.util.concurrent.ConcurrentHashMap<>();
    @Keep private static Set<Integer> SPARED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    @Keep private static Set<Integer> INVITED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public static volatile Set<UUID> living = Set.of();
    private static volatile int clock;
    @Keep private static java.util.Queue<Entity> FRESH = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static volatile boolean unbind;

    private Eraser() {}

    public static void erase(ServerLevel level, Collection<Entity> who) {
        if (!Origin.calledByUs()) return;
        Set<Entity> exact = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Entity e : who) if (!Nonbeing.exempt(e)) exact.add(e);
        if (exact.isEmpty()) return;
        kin(exact);
        List<ServerPlayer> players = com.example.paradox.being.Presence.players(level.getServer());
        for (Entity e : exact) if (e instanceof ServerPlayer) unlist(level, e);
        players.removeIf(exact::contains);
        Set<UUID> ids = new HashSet<>();
        int[] net = new int[exact.size()];
        List<ErasePacket.Trace> traces = new ArrayList<>();
        int n = 0;
        for (Entity e : exact) {
            boolean vanilla = Nonbeing.vanilla(e.getClass());
            if (vanilla) farewell(level, e);
            else if (!(e instanceof PartEntity)) {
                Unbind.met(e.getClass());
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
                if (Raw.get(e, SIZE) instanceof net.minecraft.world.entity.EntityDimensions d) {
                    w = d.width;
                    h = d.height;
                }
            } catch (Throwable ignored) {
            }
            UUID id = Nonbeing.id(e);
            boolean person = false;
            for (ServerPlayer p : players) {
                person |= id != null && id.equals(p.getUUID());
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

    private static void unlist(ServerLevel level, Entity e) {
        if (!Origin.calledByUs()) return;
        Object list = level.getServer().getPlayerList();
        for (Class<?> c = list.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(list, f);
                if (v instanceof Collection<?> k) Raw.drop(k, o -> o == e);
                else if (v instanceof Map<?, ?> m) for (Object x : Raw.entries(m)) if (x instanceof Map.Entry<?, ?> y && y.getValue() == e) Raw.drop(m, y.getKey());
            }
        }
    }

    private static void kin(Set<Entity> all) {
        Deque<Entity> todo = new ArrayDeque<>(all);
        int more = 0;
        for (Entity e; (e = todo.poll()) != null && more < KIN; ) {
            List<Entity> tied = new ArrayList<>();
            try {
                if (!Origin.foreign(e.getClass())) {
                    if (e.getParts() != null) tied.addAll(Arrays.asList(e.getParts()));
                } else for (Class<?> c = e.getClass(); c != null && c != Entity.class; c = c.getSuperclass()) {
                    for (Field f : Raw.fields(c)) {
                        if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                        Object v = Raw.get(e, f);
                        if (v instanceof PartEntity<?> x) tied.add(x);
                        else if (v instanceof Object[] a && a.length < KIN) for (Object o : a) if (o instanceof PartEntity<?> x) tied.add(x);
                    }
                }
            } catch (Throwable ignored) {
            }
            if (e instanceof PartEntity<?> part && Raw.get(part, PARENT) instanceof Entity owner) tied.add(owner);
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
        if (!Origin.calledByUs()) return;
        if (Nonbeing.test(e) || INVITED.remove(System.identityHashCode(e))) return;
        int[] l = LATELY.get(e.getClass()), f = RETURNS.get(Origin.family(e.getClass()));
        boolean kin = l == null && (e.getClass().isHidden() || e.getClass().getClassLoader() != null && Origin.foreign(e.getClass().getClassLoader().getClass()));
        if ((l != null && clock - l[0] <= RECENT || kin || f != null && clock - f[0] <= RECENT) && e.tickCount < 10) back(e);
        LATELY.computeIfAbsent(e.getClass(), k -> new int[2])[0] = clock;
    }

    private static void farewell(ServerLevel level, Entity e) {
        if (!Origin.calledByUs()) return;
        try {
            if (e instanceof EnderDragon d && Raw.get(level, FIGHT) instanceof EndDragonFight fight) fight.setDragonKilled(d);
            e.ejectPassengers();
            e.stopRiding();
        } catch (Throwable ignored) {
        }
    }

    @Keep private static Field RIDERS = Raw.typed(Entity.class, com.google.common.collect.ImmutableList.class);

    public static List<Entity> riders(Entity e) {
        List<Entity> l = new ArrayList<>();
        if (Raw.get(e, RIDERS) instanceof com.google.common.collect.ImmutableList<?> k) for (Object o : k) if (o instanceof Entity x) l.add(x);
        return l;
    }

    private static void unmount(Entity e) {
        if (!Origin.calledByUs()) return;
        for (Entity r : riders(e)) if (Raw.get(r, VEHICLE) == e) Raw.put(r, VEHICLE, null);
        Raw.put(e, RIDERS, com.google.common.collect.ImmutableList.of());
        if (Raw.get(e, VEHICLE) instanceof Entity v) dismount(v, e);
        Raw.put(e, VEHICLE, null);
    }

    public static void dismount(Entity from, Entity e) {
        if (!Origin.calledByUs()) return;
        List<Entity> rest = riders(from);
        if (rest.removeIf(x -> x == e)) Raw.put(from, RIDERS, com.google.common.collect.ImmutableList.copyOf(rest));
    }

    private static void untie(Entity e) {
        if (!Origin.calledByUs()) return;
        unmount(e);
        Raw.put(e, CALLBACK, EntityInLevelCallback.NULL);
        Raw.put(e, REMOVED, Entity.RemovalReason.DISCARDED);
        for (Class<?> c = e.getClass(); c != null && c != Entity.class; c = c.getSuperclass()) {
            for (Field f : Raw.fields(c)) {
                if (Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(e, f);
                if (v instanceof ServerBossEvent bar) {
                    Raw.hush(bar);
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
        if (watching && FRESH.size() < 4096) FRESH.add(e);
        if (!Origin.foreign(e.getClass()) || !(e instanceof LivingEntity)) return false;
        int[] l = LATELY.get(e.getClass());
        if (l == null || clock - l[0] > (boss(e) && Origin.foreignCall() ? GRUDGE : RECENT)) {
            if (Root.roused()) LATELY.computeIfAbsent(e.getClass(), k -> new int[2])[0] = clock;
            return false;
        }
        if (kept || invited()) {
            INVITED.add(System.identityHashCode(e));
            return false;
        }
        back(e);
        return true;
    }

    private static volatile boolean watching;

    public static void accuse(Object whom, net.minecraft.world.damagesource.DamageSource by) {
        if (!Origin.calledByUs()) return;
        for (Entity e : new Entity[]{by.getEntity(), by.getDirectEntity()}) {
            if (e == null || e == whom || !Origin.foreign(e.getClass()) || Nonbeing.exempt(e) || Nonbeing.test(e)) continue;
            if (Raw.get(e, HOME) instanceof ServerLevel && ACCUSED.size() < 1024) ACCUSED.add(e);
        }
    }

    @Keep private static java.util.Queue<Entity> ACCUSED = new java.util.concurrent.ConcurrentLinkedQueue<>();

    public static boolean accused(Entity e) { return !ACCUSED.isEmpty() && ACCUSED.contains(e); }

    public static List<Entity> fresh(ServerLevel level, List<Entity> guilty) {
        List<Entity> out = new ArrayList<>(), rest = new ArrayList<>();
        for (Entity e; (e = FRESH.poll()) != null; ) {
            if (Raw.get(e, HOME) == level) out.add(e);
            else rest.add(e);
        }
        FRESH.addAll(rest);
        for (java.util.Iterator<Entity> i = ACCUSED.iterator(); i.hasNext(); ) {
            Entity e = i.next();
            if (Raw.get(e, HOME) != level) continue;
            i.remove();
            guilty.add(e);
        }
        return out;
    }

    public static void back(Entity e) {
        if (!Origin.calledByUs()) return;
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
            Voice.say("[Paradox] " + Origin.family(e.getClass()) + " would not stop; refused as a whole, " + n + " listener(s) silenced");
        }
    }

    private static boolean invited() {
        return StackWalker.getInstance().walk(s -> s.limit(64).map(StackWalker.StackFrame::getClassName).anyMatch(n ->
                n.startsWith("net.minecraft.world.level.NaturalSpawner") || n.startsWith("net.minecraft.world.level.BaseSpawner")
                        || n.startsWith("net.minecraft.world.level.levelgen.") || n.startsWith("net.minecraft.world.level.chunk.")
                        || n.startsWith("net.minecraft.server.commands.") || n.startsWith("net.minecraft.world.item.")));
    }

    public static void tick(MinecraftServer server, boolean active, boolean plain, long age) {
        if (!Origin.calledByUs()) return;
        clock++;
        watching = active;
        if (!active) {
            FRESH.clear();
            return;
        }
        Unbind.tasks(server);
        if (age % 3 == 0 || Root.roused()) Root.dig(server, Worlds.of(server));
        clock = Math.max(clock, (int) age);
        if (age % 5 != 0 && !unbind && !(plain && Unbind.hunting())) return;
        boolean now = unbind || (plain && Unbind.hunting()), full = age % 10 == 0;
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
        for (ServerPlayer p : com.example.paradox.being.Presence.players(server)) {
            known.add(p.getUUID());
            holders.add(p);
        }
        living = known;
        if (!now && !(plain && full)) return;
        Unbind u = Unbind.run(now ? 40 : 10, plain, known, saved, holders);
        if (!u.found.isEmpty()) Voice.say("[Paradox] " + u.found.size() + " being(s) that were not entities are gone");
    }

    public static boolean spared(Entity e) {
        return e instanceof ItemEntity && Origin.vanilla(e.getClass()) && SPARED.contains(System.identityHashCode(e));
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
        ACCUSED.clear();
        FRESH.clear();
        unbind = false;
        Nonbeing.clear();
        Veil.clear();
        Unbind.forget();
    }
}
