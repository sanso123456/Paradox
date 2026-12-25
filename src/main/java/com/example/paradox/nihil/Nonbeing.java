package com.example.paradox.nihil;

import com.example.paradox.ParadoxBody;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class Nonbeing {
    private static final int REMEMBER = 65536;

    @Keep private static Set<Same> OBJECTS = ConcurrentHashMap.newKeySet();
    @Keep private static Queue<Same> OLD = new ConcurrentLinkedQueue<>();
    @Keep private static Set<UUID> IDS = ConcurrentHashMap.newKeySet();
    @Keep private static Queue<UUID> OLD_IDS = new ConcurrentLinkedQueue<>();
    @Keep private static Set<Class<?>> KINDS = ConcurrentHashMap.newKeySet();
    @Keep private static Set<String> FAMILIES = ConcurrentHashMap.newKeySet();
    @Keep private static Set<Integer> TYPES = ConcurrentHashMap.newKeySet();
    private static volatile boolean any;

    @Keep private static Field UUID_ = Raw.typed(Entity.class, UUID.class);
    @Keep private static Field TYPE_ = Raw.typed(Entity.class, EntityType.class);
    @Keep private static Field NET = Raw.named(Entity.class, "id", "f_19848_");
    @Keep private static Field PLACE = Raw.named(Entity.class, "position", "f_19825_");

    private Nonbeing() {}

    private static final class Same extends WeakReference<Object> {
        private final int hash;
        Same(Object o) { super(o); hash = System.identityHashCode(o); }
        @Override public int hashCode() { return hash; }
        @Override public boolean equals(Object o) {
            Object a = get();
            return this == o || a != null && o instanceof Same s && s.get() == a;
        }
    }

    public static UUID id(Entity e) {
        return Raw.get(e, UUID_) instanceof UUID u ? u : null;
    }

    public static EntityType<?> type(Entity e) {
        return Raw.get(e, TYPE_) instanceof EntityType<?> t ? t : null;
    }

    @Keep private static Vec3 NOWHERE = new Vec3(Double.NaN, Double.NaN, Double.NaN);

    public static Vec3 place(Entity e) {
        if (PLACE != null && Raw.get(e, PLACE) instanceof Vec3 v) return v;
        try {
            return new Vec3(e.getX(), e.getY(), e.getZ());
        } catch (Throwable t) {
            return NOWHERE;
        }
    }

    public static boolean vanilla(Class<?> c) { return Origin.vanilla(c); }

    public static int net(Entity e) {
        return NET == null ? e.getId() : (int) Raw.number(e, NET);
    }

    public static boolean exempt(Object e) {
        if (e.getClass() == ParadoxBody.class) return com.example.paradox.being.Presence.wears(e);
        if (!(e instanceof Player)) return false;
        boolean plain = vanilla(e.getClass());
        if (!(e instanceof ServerPlayer p)) return plain && e.getClass().getName().startsWith("net.minecraft.client.player.");
        if (plain) return listed(p) || wired(p);
        return !OUTCAST.contains(new Same(e)) && wired(p) && listed(p);
    }

    @Keep private static java.lang.reflect.Field TALK = Raw.typed(ServerPlayer.class, net.minecraft.server.network.ServerGamePacketListenerImpl.class);
    @Keep private static java.lang.reflect.Field LINE = Raw.typed(net.minecraft.server.network.ServerGamePacketListenerImpl.class, net.minecraft.network.Connection.class);
    @Keep private static java.lang.reflect.Field PIPE = Raw.typed(net.minecraft.network.Connection.class, io.netty.channel.Channel.class);

    private static boolean wired(ServerPlayer p) {
        try {
            Object talk = Raw.get(p, TALK), line = talk == null ? null : Raw.get(talk, LINE), pipe = line == null ? null : Raw.get(line, PIPE);
            return pipe instanceof io.netty.channel.Channel c && !(c instanceof io.netty.channel.embedded.EmbeddedChannel)
                    && c.getClass().getName().startsWith("io.netty.") && c.isActive();
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean listed(ServerPlayer p) {
        MinecraftServer s = p.getServer();
        if (s == null) s = ServerLifecycleHooks.getCurrentServer();
        if (s == null) return false;
        if (s.getPlayerList() == null) Form.fill();
        if (s.getPlayerList() == null) return p.serverLevel().players().contains(p);
        for (Object o : Raw.inside(s.getPlayerList().getPlayers())) if (o == p) return true;
        return false;
    }

    @Keep private static Set<Same> OUTCAST = ConcurrentHashMap.newKeySet();

    public static void outcast(ServerPlayer p) {
        if (!Origin.calledByUs()) return;
        OUTCAST.add(new Same(p));
    }

    public static boolean test(Object o) {
        if (!any || !(o instanceof Entity e) || exempt(e)) return false;
        if (OBJECTS.contains(new Same(e))) return true;
        UUID u = id(e);
        if (u != null && IDS.contains(u)) return true;
        if (!FAMILIES.isEmpty() && Origin.foreign(e.getClass()) && FAMILIES.contains(Origin.family(e.getClass()))) return true;
        return !KINDS.isEmpty() && KINDS.contains(e.getClass()) || !TYPES.isEmpty() && TYPES.contains(System.identityHashCode(type(e)));
    }

    public static boolean active() { return any; }

    public static void wake() {
        any |= !IDS.isEmpty() || !KINDS.isEmpty() || !FAMILIES.isEmpty() || !OBJECTS.isEmpty();
    }

    public static boolean known(UUID u) { return u != null && IDS.contains(u); }

    public static boolean banned(Class<?> kind) { return KINDS.contains(kind); }

    public static void add(Entity e) {
        if (!Origin.calledByUs()) return;
        if (exempt(e)) return;
        Same s = new Same(e);
        if (OBJECTS.add(s)) OLD.add(s);
        for (Same x; OBJECTS.size() > REMEMBER && (x = OLD.poll()) != null; ) OBJECTS.remove(x);
        id(id(e));
        any = true;
    }

    public static void id(UUID u) {
        if (!Origin.calledByUs()) return;
        if (u == null) return;
        if (IDS.add(u)) OLD_IDS.add(u);
        for (UUID x; IDS.size() > REMEMBER && (x = OLD_IDS.poll()) != null; ) IDS.remove(x);
        any = true;
    }

    public static void kind(Entity e) {
        if (!Origin.calledByUs()) return;
        if (exempt(e) || e instanceof Player || vanilla(e.getClass())) return;
        KINDS.add(e.getClass());
        EntityType<?> t = type(e);
        if (t != null && !borrowed(e, t)) TYPES.add(System.identityHashCode(t));
        any = true;
    }

    public static void families(Set<String> all) {
        if (!Origin.calledByUs()) return;
        FAMILIES.addAll(all);
        any |= !all.isEmpty();
    }

    public static void family(Class<?> c) {
        if (!Origin.calledByUs()) return;
        if (!Origin.foreign(c)) return;
        FAMILIES.add(Origin.family(c));
        any = true;
    }

    private static boolean borrowed(Entity e, EntityType<?> t) {
        for (Field f : Raw.fields(EntityType.class)) {
            if (Raw.isStatic(f) && f.getType() == EntityType.class && Raw.get(null, f) == t) return true;
        }
        return false;
    }

    public static Map<String, Integer> size() {
        return Map.of("ids", IDS.size(), "kinds", KINDS.size(), "families", FAMILIES.size());
    }

    public static void clear() {
        if (!Origin.calledByUs()) return;
        OBJECTS.clear();
        OLD.clear();
        IDS.clear();
        OLD_IDS.clear();
        KINDS.clear();
        TYPES.clear();
        FAMILIES.clear();
        OUTCAST.clear();
        any = false;
    }
}
