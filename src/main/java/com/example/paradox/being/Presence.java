package com.example.paradox.being;

import com.example.paradox.nihil.Keep;
import com.example.paradox.Paradox;
import com.example.paradox.ParadoxBody;
import com.example.paradox.ParadoxCommand;
import com.example.paradox.Settings;
import com.example.paradox.net.Wire;
import com.example.paradox.nihil.Eraser;
import com.example.paradox.nihil.Fence;
import com.example.paradox.nihil.Excise;
import com.example.paradox.nihil.Form;
import com.example.paradox.nihil.Mend;
import com.example.paradox.nihil.Nonbeing;
import com.example.paradox.nihil.Origin;
import com.example.paradox.nihil.Raw;
import com.example.paradox.nihil.Veil;
import com.example.paradox.nihil.Worlds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.concurrent.ConcurrentHashMap;

public final class Presence {
    private static final double SCENE = 96;
    private static final int SUSPECT = 160;

    private static MinecraftServer current;
    private static int lost;
    private static long clock;
    private static ParadoxBody body;
    private static boolean mine;
    private static ServerLevel abode;
    private static int refused, pause;
    @Keep private static Map<UUID, double[]> HELD = new ConcurrentHashMap<>();
    @Keep private static Map<UUID, Map<Item, Long>> USED = new ConcurrentHashMap<>();
    @Keep private static Map<UUID, int[]> TRIES = new HashMap<>();

    private Presence() {}

    public static boolean summon(ServerLevel level, double x, double y, double z, ServerPlayer by) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return false;
        adopt(level.getServer());
        if (Axiom.sure().active()) return false;
        if (by != null) {
            Vec3 look = by.getLookAngle();
            double l = Math.sqrt(look.x * look.x + look.z * look.z);
            if (l > 0.01) {
                for (double d = 7; d >= 3; d--) {
                    double tx = Math.floor(by.getX() + look.x / l * d) + 0.5, tz = Math.floor(by.getZ() + look.z / l * d) + 0.5;
                    if (free(level, tx, y, tz) && free(level, tx, y + 1, tz)) {
                        x = tx;
                        z = tz;
                        break;
                    }
                }
            }
        }
        Axiom.begin(x, y, z, where(level));
        if (!Axiom.sure().active()) return false;
        HELD.clear();
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz < SCENE * SCENE) {
                p.stopRiding();
                HELD.put(p.getUUID(), new double[]{p.getX(), p.getY(), p.getZ()});
            }
        }
        Wire.scene(level.getServer());
        return true;
    }

    private static boolean free(ServerLevel level, double x, double y, double z) {
        return level.isEmptyBlock(new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)));
    }

    public static boolean end(MinecraftServer server) {
        if (!Origin.calledBy(ParadoxCommand.class) || Origin.foreignCall()) return false;
        return finish(server);
    }

    private static boolean finish(MinecraftServer server) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return false;
        adopt(server);
        boolean was = Axiom.sure().active();
        if (was && !Axiom.end()) return false;
        lift(server);
        return was;
    }

    private static void lift(MinecraftServer server) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        if (Axiom.sure().active()) return;
        reach = null;
        safely(() -> com.example.paradox.nihil.Gate.guard(false));
        HELD.clear();
        USED.clear();
        TRIES.clear();
        Eraser.clear();
        Fence.forgive();
        for (ServerPlayer p : players(server)) recall(p);
        body = null;
        for (ServerLevel w : Worlds.of(server)) {
            for (Entity e : Excise.everyone(w)) {
                if (e.getClass() != ParadoxBody.class) continue;
                mine = true;
                try {
                    e.discard();
                } catch (Throwable ignored) {
                } finally {
                    mine = false;
                }
                Excise.cut(w, o -> o == e, java.util.Set.of(e.getUUID()));
            }
        }
        Wire.scene(server);
    }

    public static List<ServerPlayer> players(MinecraftServer server) {
        try {
            return new ArrayList<>(server.getPlayerList().getPlayers());
        } catch (Throwable t) {
            List<ServerPlayer> l = new ArrayList<>();
            for (ServerLevel w : Worlds.of(server)) for (Object o : Raw.inside(w.players())) if (o instanceof ServerPlayer p) l.add(p);
            return l;
        }
    }

    public static String describe() {
        Axiom.View v = Axiom.view();
        return v.active() ? String.format("%.0f %.0f %.0f (%d)", v.x(), v.y(), v.z(), v.age()) : "-";
    }

    private static long where(ServerLevel level) {
        return Axiom.where(level.dimension().location().toString());
    }

    private static boolean adopt(MinecraftServer server) {
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).toAbsolutePath().getParent().resolve("data").resolve("paradox.bin");
        Thread main = server.isSameThread() || !Thread.currentThread().getName().equals("Server thread") ? server.getRunningThread() : Thread.currentThread();
        BooleanSupplier alive = main::isAlive;
        if (server == current) {
            Axiom.tend(file, server, alive);
            return true;
        }
        MinecraftServer now = ServerLifecycleHooks.getCurrentServer();
        if (now != null && server != now) return false;
        if (server == Mend.server()) {
            current = server;
            Axiom.tend(file, server, alive);
            return true;
        }
        current = server;
        if (!Axiom.open(file, server, alive)) {
            Axiom.tend(file, server, alive);
            Mend.server(server);
            return true;
        }
        Mend.server(server);
        Form.forget();
        lost = 0;
        body = null;
        refused = pause = 0;
        HELD.clear();
        USED.clear();
        TRIES.clear();
        Eraser.clear();
        Fence.open(file, alive);
        Fence.protect(file);
        return true;
    }

    private static final String AWAY = "paradoxAway";

    private static void exile(ServerPlayer p) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        CompoundTag t = p.getPersistentData();
        if (!t.contains(AWAY)) t.putInt(AWAY, p.gameMode.getGameModeForPlayer().getId());
        p.setGameMode(GameType.SPECTATOR);
    }

    private static void recall(ServerPlayer p) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        CompoundTag t = p.getPersistentData();
        if (!t.contains(AWAY)) return;
        p.setGameMode(GameType.byId(t.getInt(AWAY)));
        t.remove(AWAY);
    }

    public static boolean typed(ServerPlayer p, String command) {
        if (p == null || command == null || !command.trim().replaceAll("\\s+", " ").equals("paradox end") || !p.hasPermissions(2)) return false;
        MinecraftServer s = p.getServer();
        if (s == null) return false;
        boolean was = Axiom.sure().active();
        if (was && !Axiom.end()) return true;
        if (s.isSameThread()) leave(s, p, was);
        else s.execute(() -> leave(s, p, was));
        return true;
    }

    private static void leave(MinecraftServer s, ServerPlayer p, boolean was) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        lift(s);
        p.sendSystemMessage(Component.translatable(was ? "commands.paradox.end" : "commands.paradox.none"));
    }

    public static boolean holds(ServerPlayer p) {
        return p != null && !HELD.isEmpty() && HELD.containsKey(p.getUUID());
    }

    public static boolean held(UUID id) { return HELD.containsKey(id); }

    public static boolean acts(ServerPlayer p) {
        if (holds(p)) return true;
        if (p != null && Axiom.active()) {
            Inventory inv = p.getInventory();
            if (inv.selected >= 0 && inv.selected < inv.items.size()) used(p, Veil.in(inv.items.get(inv.selected)));
            if (!inv.offhand.isEmpty()) used(p, Veil.in(inv.offhand.get(0)));
        }
        return false;
    }

    private static void used(ServerPlayer p, Item i) {
        if (Veil.suspicious(i)) USED.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>()).put(i, clock);
    }

    public static boolean lets(Object e, Entity.RemovalReason why) {
        if (mine || e.getClass() != ParadoxBody.class || !(e instanceof ParadoxBody b) || b.level() != null && b.level().isClientSide()) return true;
        if (b != body || !Axiom.active()) return true;
        if (why != Entity.RemovalReason.KILLED && why != Entity.RemovalReason.DISCARDED) return true;
        blame();
        return false;
    }

    public static boolean invited(Object e) {
        if (e.getClass() != ParadoxBody.class || !(e instanceof ParadoxBody b) || b == body) return false;
        if (b.own) return true;
        if (b.level() instanceof ServerLevel level) {
            Vec3 at = Nonbeing.place(b);
            level.getServer().execute(() -> summon(level, at.x, Math.floor(at.y), at.z, null));
        }
        return true;
    }

    public static void struck(DamageSource source) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        Axiom.View v = Axiom.view();
        if (!v.active()) return;
        Entity from = source == null ? null : source.getEntity();
        if (from instanceof ServerPlayer p) {
            if (Veil.add(Veil.in(p.getMainHandItem()))) Wire.scene(current);
        } else if (from != null && from.level() instanceof ServerLevel l) {
            Eraser.erase(l, List.of(from));
        }
        Wire.denied(current, v);
    }

    private static void blame() {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        boolean any = false;
        for (Map<Item, Long> m : USED.values()) {
            for (Map.Entry<Item, Long> e : m.entrySet()) if (clock - e.getValue() <= SUSPECT) any |= Veil.add(e.getKey());
        }
        USED.clear();
        if (any) Wire.scene(current);
    }

    public static void tick(MinecraftServer server) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        if (!Worlds.ours(server)) return;
        Axiom.settle();
        safely(Mend::restore);
        boolean[] in = {server == current};
        safely(() -> in[0] = adopt(server));
        if (!in[0]) return;
        safely(Settings::keep);
        safely(Nonbeing::wake);
        safely(Veil::wake);
        Axiom.View v = Axiom.sure();
        clock = Math.max(clock + 1, v.age());
        mine = false;
        pause = Math.min(pause, 20);
        refused = Math.max(0, Math.min(refused, 20));
        if (clock % 100 == 1) safely(() -> ParadoxCommand.ensure(server));
        safely(() -> Fence.watch(v.active()));
        safely(() -> com.example.paradox.nihil.Gate.guard(v.active()));
        safely(() -> Eraser.tick(server, v.active() && v.age() >= Timeline.FREE, Settings.erasePlain, v.age()));
        if (v.active()) {
            if (clock % 40 == 7) safely(com.example.paradox.guard.Watch::arm);
        } else safely(com.example.paradox.guard.Watch::release);
        reach = null;
        if (!v.active()) {
            if (clock % 20 == 0) for (ServerPlayer p : players(server)) recall(p);
            return;
        }
        ServerLevel level = null;
        java.util.Set<ServerLevel> worlds = Worlds.of(server);
        for (ServerLevel l : worlds) if (where(l) == v.where()) level = l;
        if (abode != null && abode != level && worlds.contains(abode) && (level == null || where(abode) == v.where())) level = abode;
        abode = level;
        if (level != null) {
            ServerLevel here = level;
            safely(() -> Form.learn(server, here));
        }
        if (level == null) {
            if (++lost > 100) {
                lost = 0;
                List<ServerPlayer> l = players(server);
                ServerLevel to = l.isEmpty() ? server.overworld() : l.get(0).serverLevel();
                if (l.isEmpty()) Axiom.move(v.x(), v.y(), v.z(), where(to));
                else Axiom.move(l.get(0).getX() + 6, l.get(0).getY(), l.get(0).getZ(), where(to));
            }
            return;
        }
        lost = 0;
        long age = v.age();
        ServerLevel home = level;
        if (age < Timeline.FREE) safely(() -> hold(home));
        else safely(() -> HELD.clear());

        double[] at = {v.x(), v.y(), v.z()};
        if (age >= Timeline.FREE) reach = new Reach(level, at[0], at[1], at[2], Settings.sight);
        if (age >= Timeline.FREE) safely(() -> hunt(home, v, at));
        Axiom.step(at[0], at[1], at[2]);
        safely(() -> embody(home, at, age));
        if (age % 5 == 0) safely(() -> Wire.scene(server));
    }

    private static void safely(Runnable r) {
        for (int i = 0; ; i++) {
            try {
                r.run();
                return;
            } catch (Throwable t) {
                if (i == 1) Axiom.settle();
                Mend.restore();
                if (i < 12 && t instanceof NullPointerException || i == 0) continue;
                com.example.paradox.core.Threshold.report(t);
                return;
            }
        }
    }

    private static void hold(ServerLevel level) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        for (ServerPlayer p : level.players()) {
            double[] a = HELD.get(p.getUUID());
            if (a == null) continue;
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            double dx = p.getX() - a[0], dy = p.getY() - a[1], dz = p.getZ() - a[2];
            if (dx * dx + dy * dy + dz * dz > 0.25) p.connection.teleport(a[0], a[1], a[2], p.getYRot(), p.getXRot());
        }
    }

    private static void hunt(ServerLevel level, Axiom.View v, double[] at) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        double sight = Settings.sight, near = Double.MAX_VALUE;
        List<Entity> seen = new ArrayList<>();
        Entity next = null;
        if (v.age() % 2 == 0) {
            boolean here = false;
            for (Entity e : Excise.everyone(level)) {
                if (e == body) here = true;
                for (Entity r : Eraser.riders(e)) {
                    if (!Origin.foreign(r.getClass()) || Nonbeing.exempt(r)) continue;
                    if (Nonbeing.test(r)) Eraser.dismount(e, r);
                    else if (Eraser.boss(r) || distance(Nonbeing.place(r), at) < sight * sight) seen.add(r);
                    Eraser.dismount(e, r);
                }
                if (Nonbeing.exempt(e)) continue;
                boolean again = Nonbeing.test(e);
                if (again) Eraser.back(e);
                Vec3 p = Nonbeing.place(e);
                double d = distance(p, at);
                boolean strange = Origin.foreign(e.getClass());
                if (again || nowhere(p) || d < sight * sight && !Eraser.spared(e) || strange && (Eraser.boss(e) || e instanceof net.minecraft.world.entity.LivingEntity && Excise.lies(level, e, p))) seen.add(e);
                else if (d < near) {
                    near = d;
                    next = e;
                }
            }
            if (body != null && !here && body.getRemovalReason() == null) lost();
        }
        if (!seen.isEmpty()) {
            seen.sort((a, b) -> Double.compare(distance(Nonbeing.place(a), at), distance(Nonbeing.place(b), at)));
            Vec3 aim = Nonbeing.place(seen.get(0));
            Axiom.struckAt(aim.x, aim.y, aim.z);
            Eraser.erase(level, seen);
        }
        ServerPlayer close = people(level, at, sight);
        if (seen.isEmpty()) {
            Vec3 to = close != null ? new Vec3(close.getX(), close.getY(), close.getZ()) : next != null && near < 192 * 192 ? Nonbeing.place(next) : null;
            if (to != null) approach(at, to, close != null ? 7 : sight * 0.5);
        }
    }

    public static void glimpse(ServerLevel level) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        if (level.getServer() != current) return;
        if (body != null && (level == abode || where(level) == Axiom.view().where()) && Form.broken(body)) scrap(level);
        List<Entity> guilty = new ArrayList<>(), fresh = Eraser.fresh(level, guilty);
        Axiom.View v = Axiom.view();
        if (!v.active() || v.age() < Timeline.FREE || where(level) != v.where() && level != abode) return;
        double[] at = {v.x(), v.y(), v.z()};
        List<Entity> seen = new ArrayList<>(guilty);
        for (Entity e : fresh) if (!Nonbeing.exempt(e) && (nowhere(Nonbeing.place(e)) || distance(Nonbeing.place(e), at) < (double) Settings.sight * Settings.sight && !Eraser.spared(e))) seen.add(e);
        if (v.age() % 2 == 1) for (Entity e : Excise.everyone(level)) {
            if (Nonbeing.exempt(e) || !Origin.foreign(e.getClass())) continue;
            boolean again = Nonbeing.test(e);
            if (again) Eraser.back(e);
            if (again || nowhere(Nonbeing.place(e)) || distance(Nonbeing.place(e), at) < (double) Settings.sight * Settings.sight || Eraser.boss(e)) seen.add(e);
        }
        if (!seen.isEmpty()) Eraser.erase(level, seen);
    }

    public static boolean wears(Object e) { return e == body || !Axiom.active() || !(Raw.get(e, Eraser.HOME) instanceof ServerLevel); }

    private record Reach(ServerLevel level, double x, double y, double z, double sight) {}

    private static volatile Reach reach;

    public static boolean watches() { return reach != null; }

    public static boolean meets(Object o) {
        Reach r = reach;
        if (r == null || !(o instanceof net.minecraft.world.entity.LivingEntity e) || !Origin.foreign(e.getClass()) || Raw.get(e, Eraser.HOME) != r.level || Nonbeing.exempt(e)) return false;
        Vec3 p = Nonbeing.place(e);
        double x = p.x - r.x, y = p.y - r.y, z = p.z - r.z;
        return nowhere(p) || x * x + y * y + z * z < r.sight * r.sight || Eraser.boss(e);
    }

    private static ServerPlayer people(ServerLevel level, double[] at, double sight) {
        ServerPlayer best = null;
        double least = 160 * 160;
        for (ServerPlayer p : new ArrayList<>(level.players())) {
            double d = distance(new Vec3(p.getX(), p.getY(), p.getZ()), at);
            if (d < least) {
                least = d;
                best = p;
            }
            if (!Settings.erasePlayers || d > sight * sight || !p.gameMode.isSurvival() || p.isDeadOrDying() || p.tickCount < 60) continue;
            int[] t = TRIES.computeIfAbsent(p.getUUID(), k -> new int[2]);
            if (p.tickCount < t[1]) t[0] = 0;
            if (t[0] >= 3) {
                if (Origin.vanilla(p.getClass())) exile(p);
                else {
                    Nonbeing.outcast(p);
                    Raw.drop(level.getServer().getPlayerList().getPlayers(), o -> o == p);
                    Eraser.erase(level, List.of(p));
                }
                t[0] = 0;
                continue;
            }
            if (t[0] > 0 && p.tickCount - t[1] < 10) continue;
            t[0]++;
            t[1] = p.tickCount;
            Axiom.struckAt(p.getX(), p.getY() + 1, p.getZ());
            if (Eraser.kill(p)) {
                t[0] = 0;
                Wire.mark(level, p);
            } else {
                Inventory v = p.getInventory();
                boolean any = false;
                for (List<ItemStack> l : List.of(v.items, v.armor, v.offhand)) for (ItemStack s : l) any |= Veil.add(Veil.in(s));
                if (any) Wire.scene(current);
            }
        }
        return best;
    }

    private static boolean nowhere(Vec3 p) { return !(Math.abs(p.x) < 3.1E7 && Math.abs(p.y) < 1.0E7 && Math.abs(p.z) < 3.1E7); }

    private static double distance(Vec3 p, double[] a) {
        double x = p.x - a[0], y = p.y - a[1], z = p.z - a[2];
        double d = x * x + y * y + z * z;
        return Double.isNaN(d) ? Double.MAX_VALUE : d;
    }

    private static void approach(double[] at, Vec3 to, double keep) {
        double x = to.x - at[0], y = to.y - at[1], z = to.z - at[2];
        double l = Math.sqrt(x * x + z * z);
        if (l > keep) {
            double s = Math.min(0.3, (l - keep) * 0.03) / l;
            at[0] += x * s;
            at[2] += z * s;
        }
        at[1] += Math.max(-0.12, Math.min(0.12, y * 0.05));
    }

    private static void embody(ServerLevel level, double[] at, long age) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        if (age < Timeline.DESCENT) return;
        double y = at[1] + Timeline.height(age);
        if (body != null && body.getRemovalReason() == null && body.level() == level && !Form.broken(body)) {
            body.setPos(at[0], y, at[2]);
            return;
        }
        if (body != null) {
            Object old = body;
            for (ServerLevel w : Worlds.of(level.getServer())) Excise.cut(w, e -> e == old, java.util.Set.of());
        }
        body = null;
        if (pause-- > 0 || !level.isLoaded(new BlockPos((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2])))) return;
        ParadoxBody b = new ParadoxBody(kind(), level);
        b.setPos(at[0], y, at[2]);
        b.own = true;
        body = b;
        boolean in = false;
        try {
            in = level.addFreshEntity(b);
        } catch (Throwable ignored) {
        }
        if (!in && b.getRemovalReason() == null && !Excise.everyone(level).contains(b)) in = Excise.admit(level, b);
        if (in) {
            Form.wear(b);
            refused = 0;
        } else {
            body = null;
            refused++;
            blame();
            pause = Math.min(20, 5 * refused);
        }
    }

    @Keep private static net.minecraft.world.entity.EntityType<ParadoxBody> KIND;

    private static net.minecraft.world.entity.EntityType<ParadoxBody> kind() {
        if (KIND == null) KIND = Paradox.BODY.get();
        return KIND;
    }

    private static void scrap(ServerLevel level) {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        Object old = body;
        body = null;
        pause = 0;
        Excise.cut(level, e -> e == old, java.util.Set.of());
        blame();
    }

    private static void lost() {
        if (!com.example.paradox.nihil.Origin.calledByUs()) return;
        body = null;
        pause = 5;
        blame();
    }
}
