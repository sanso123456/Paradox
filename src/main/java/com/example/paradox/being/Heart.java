package com.example.paradox.being;

import com.example.paradox.nihil.Fence;
import com.example.paradox.nihil.Mend;
import com.example.paradox.nihil.Origin;

import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

final class Heart extends Thread {
    static final int BEGIN = 1, END = 2, MOVE = 3, OPEN = 4;
    private static final int WAITING = 0, YES = 1, NO = 2;
    private static final String US = "com.example.paradox.";
    private static final String[] TRUSTED = {"java.", "javax.", "jdk.internal.", "sun.", "net.minecraft.", "net.minecraftforge.", "com.mojang.", "cpw.mods.", "io.netty.", "it.unimi.", "com.google."};
    private static final String[] MOUTHS = {"net.minecraft.network.Connection", "net.minecraft.server.network.ServerGamePacketListenerImpl", "net.minecraft.server.dedicated.DedicatedServer",
            "net.minecraft.server.rcon.", "net.minecraft.world.level.BaseCommandBlock", "net.minecraft.server.ServerFunctionManager", "net.minecraft.commands.CommandFunction"};

    private static volatile Heart one;
    private static volatile Wish wish;
    private volatile int beats;
    private volatile long last = System.nanoTime();
    private final long born = System.nanoTime();
    private final boolean legit;
    private final Object server;
    private final BooleanSupplier alive;
    private final long[] first;

    private static final class Wish {
        final int kind;
        final long[] next;
        final Thread from = Thread.currentThread();
        final Object server;
        volatile int answer;

        Wish(int kind, long[] next, Object server) {
            this.kind = kind;
            this.next = next.clone();
            this.server = server;
        }
    }

    private Heart(Object server, BooleanSupplier alive, long[] first) {
        super("paradox-heart");
        legit = Origin.calledBy(Heart.class);
        this.server = server;
        this.alive = alive;
        this.first = first.clone();
        setDaemon(true);
        setPriority(MAX_PRIORITY);
    }

    private static Heart start(Object server, BooleanSupplier alive, long[] first) {
        Heart h = new Heart(server, alive, first);
        one = h;
        h.start();
        return h;
    }

    @Override public void run() {
        if (!legit) return;
        long[] truth = first;
        Object[] memory = null;
        Object home = server;
        BooleanSupplier on = alive;
        long at = System.nanoTime(), since = born;
        while (true) {
            try {
                while (true) {
                    try {
                        while (on.getAsBoolean()) {
                            Wish w = wish;
                            if (w != null && w.answer == WAITING) {
                                boolean yes = w.kind == OPEN ? w.server != home : allowed(w) && !(w.kind == BEGIN && truth[Axiom.ACTIVE] == 1);
                                if (yes && w.kind == OPEN) {
                                    wish = null;
                                    w.answer = YES;
                                    return;
                                }
                                if (yes) {
                                    truth = w.next.clone();
                                    Axiom.lay(truth);
                                    at = System.nanoTime();
                                }
                                w.answer = yes ? YES : NO;
                                wish = null;
                                LockSupport.unpark(w.from);
                            }
                            memory = Mend.tend(memory);
                            long now = System.nanoTime();
                            long[] c = Axiom.look();
                            if (c != null && Axiom.follows(truth, c, (now - at) / 1_000_000)) {
                                if (c[Axiom.VERSION] != truth[Axiom.VERSION]) at = now;
                                truth = c.clone();
                            } else {
                                Axiom.lay(truth);
                            }
                            Heart o = one;
                            if (o != null && o != this && o.isAlive() && o.born < since && o.server == home && now - o.last < 1_000_000_000L) return;
                            one = this;
                            last = now;
                            beats++;
                            Thread.interrupted();
                            LockSupport.parkNanos(10_000_000);
                        }
                        return;
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean live(Heart h) { return h != null && h.legit && h.isAlive(); }

    @SuppressWarnings({"deprecation", "removal"})
    static void sync() {
        Heart h = one;
        if (!live(h) || Thread.currentThread() == h) return;
        int n = h.beats;
        LockSupport.unpark(h);
        long end = System.nanoTime() + 50_000_000L, soon = end - 47_000_000L;
        while (h.beats - n < 2 && System.nanoTime() < end) {
            LockSupport.unpark(h);
            Thread.onSpinWait();
            if (System.nanoTime() > soon) {
                soon += 2_000_000L;
                try {
                    h.resume();
                } catch (Throwable ignored) {
                }
                Heart now = one;
                if (now != h) {
                    if (!live(now)) return;
                    h = now;
                    n = h.beats;
                }
            }
        }
    }

    static void keep(Object server, BooleanSupplier alive) {
        Heart h = one;
        long end = System.nanoTime() + 60_000_000L;
        while (!live(h) && System.nanoTime() < end) {
            LockSupport.parkNanos(1_000_000);
            h = one;
        }
        if (live(h) && System.nanoTime() - h.last < 3_000_000_000L) return;
        long[] now = Axiom.look();
        start(server, alive, now == null ? Axiom.blank() : now);
    }

    static boolean open(Object server, BooleanSupplier alive, long[] first) {
        Heart h = one;
        if (live(h) && !ask(OPEN, first, server)) return false;
        start(server, alive, first);
        return true;
    }

    static boolean ask(int kind, long[] next, Object server) {
        Heart h = one;
        if (!live(h)) return false;
        Wish w = new Wish(kind, next, server);
        long end = System.nanoTime() + 2_000_000_000L;
        while (w.answer == WAITING && System.nanoTime() < end) {
            wish = w;
            LockSupport.unpark(h);
            LockSupport.parkNanos(200_000);
        }
        if (w.answer == WAITING && allowed(w)) {
            start(h.server, h.alive, next);
            Axiom.lay(next);
            return true;
        }
        if (w.answer != YES && kind == END) Fence.dare();
        return w.answer == YES;
    }

    private static boolean allowed(Wish w) {
        StackTraceElement[] st = w.from.getStackTrace();
        int i = 0;
        while (i < st.length && !st[i].getClassName().equals(Axiom.class.getName())) i++;
        while (i < st.length && st[i].getClassName().equals(Axiom.class.getName())) i++;
        if (i == 0 || i >= st.length || !ours(st[i]) || !st[i].getClassName().equals(Presence.class.getName())) return false;
        return w.kind != END || spoken(st, i);
    }

    private static boolean ours(StackTraceElement f) {
        return f.getClassName().startsWith(US) && java.util.Objects.equals(f.getModuleName(), Heart.class.getModule().getName());
    }

    static boolean spoken(StackTraceElement[] st, int from) {
        boolean mouth = false, wire = false, clean = true;
        for (int i = from; i < st.length; i++) {
            String n = st[i].getClassName();
            for (String m : MOUTHS) mouth |= n.startsWith(m);
            wire |= n.startsWith("io.netty.") && n.endsWith("EventLoop") || n.startsWith("io.netty.util.concurrent.SingleThreadEventExecutor");
            if (n.contains("$Proxy")) clean = false;
            if (ours(st[i])) continue;
            boolean known = false;
            for (String t : TRUSTED) known |= n.startsWith(t);
            clean &= known;
        }
        return mouth && (clean || wire);
    }
}
