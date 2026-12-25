package com.example.paradox.core;

import com.example.paradox.being.Presence;
import com.example.paradox.nihil.Eraser;
import com.example.paradox.nihil.Mend;
import com.example.paradox.nihil.Nonbeing;
import com.example.paradox.nihil.Raw;
import com.example.paradox.nihil.Unbind;
import com.example.paradox.nihil.Veil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.function.Consumer;

public final class Threshold {
    private static long told;

    private Threshold() {}

    public static void report(Throwable t) {
        long now = System.currentTimeMillis();
        if (Math.abs(now - told) < 5000) return;
        told = now;
        com.example.paradox.nihil.Voice.say("[Paradox] a step failed", t);
    }

    public static void born(Object e) {
        try {
            Unbind.born((Entity) e);
        } catch (Throwable ignored) {
        }
    }

    public static boolean gone(Object e) {
        try {
            return Nonbeing.test(e);
        } catch (Throwable t) {
            Mend.restore();
            try {
                return Nonbeing.test(e);
            } catch (Throwable again) {
                return false;
            }
        }
    }

    public static boolean refused(Object e) { return refused(e, false); }

    public static boolean refused(Object e, boolean loaded) {
        try {
            return Presence.invited(e) || Eraser.refuses(e, loaded);
        } catch (Throwable t) {
            Mend.restore();
            return gone(e);
        }
    }

    public static Object one(Object e) { return gone(e) ? null : e; }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Iterable all(Iterable in) {
        return in == null || !Nonbeing.active() ? in : () -> new Rest(in.iterator());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Consumer each(Consumer to) {
        return to == null || !Nonbeing.active() && !Presence.watches() && !com.example.paradox.nihil.Unbind.met() ? to : o -> {
            if (o instanceof com.example.paradox.ParadoxBody || gone(o) || Presence.meets(o)) return;
            try {
                to.accept(o);
            } catch (Throwable t) {
                if (!spare(t)) throw t;
            }
        };
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static AbortableIterationConsumer until(AbortableIterationConsumer to) {
        return to == null || !Nonbeing.active() ? to
                : o -> gone(o) ? AbortableIterationConsumer.Continuation.CONTINUE : to.accept(o);
    }

    private static final class Rest implements Iterator<Object> {
        private final Iterator<?> in;
        private Object next;
        private boolean ready;

        Rest(Iterator<?> in) { this.in = in; }

        @Override public boolean hasNext() {
            while (!ready && in.hasNext()) ready = !gone(next = in.next());
            return ready;
        }

        @Override public Object next() {
            if (!hasNext()) throw new NoSuchElementException();
            ready = false;
            return next;
        }
    }

    public static boolean veiled(Object stack) {
        try {
            return Veil.covers(stack);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean stays(Object e, Object why) {
        try {
            return !Presence.lets(e, (Entity.RemovalReason) why);
        } catch (Throwable t) {
            report(t);
            return false;
        }
    }

    public static boolean watching(Object e, Object why) {
        try {
            if (Presence.watches() && why instanceof net.minecraft.world.damagesource.DamageSource s) Eraser.accuse(e, s);
            return e instanceof ServerPlayer p && Presence.holds(p);
        } catch (Throwable t) {
            return false;
        }
    }

    public static Object people(Object list) { return list != null ? list : com.example.paradox.nihil.Form.people(); }

    private static long spared;

    public static boolean spare(Throwable t) {
        try {
            if (!com.example.paradox.nihil.Root.theirs(t)) return false;
            if (spared++ % 200 == 0) com.example.paradox.nihil.Voice.say("[Paradox] a mod that was cut off tried to take the game down with it: " + t);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    public static boolean acts(Object connection) {
        try {
            return Presence.acts(((ServerGamePacketListenerImpl) connection).player);
        } catch (Throwable t) {
            report(t);
            return false;
        }
    }

    public static void tick(Object server) {
        try {
            last = System.nanoTime();
            com.example.paradox.nihil.Raw.free();
            com.example.paradox.nihil.Form.fill();
            Presence.tick((MinecraftServer) server);
            beat = ((MinecraftServer) server).getTickCount();
        } catch (Throwable t) {
            report(t);
        }
    }

    private static volatile long last;
    private static ServerLevel first;
    private static int beat;

    private static boolean orphaned() { return Math.abs(System.nanoTime() - last) > 1_000_000_000L; }

    public static void level(Object level) {
        try {
            if (last == 0) last = System.nanoTime();
            if (!(level instanceof ServerLevel l)) return;
            if (first == null || first.getServer() != l.getServer()) first = l;
            int now = l.getServer().getTickCount();
            if (first == l && now != beat && now != beat + 1) {
                beat = now - 1;
                lone = System.nanoTime();
                Presence.tick(l.getServer());
                return;
            }
            if (!orphaned()) return;
            if (first == l) alone(l.getServer());
        } catch (Throwable t) {
            report(t);
        }
    }

    public static void before(Object level) {
        try {
            com.example.paradox.nihil.Raw.free();
            com.example.paradox.nihil.Form.fill();
            Presence.glimpse((ServerLevel) level);
        } catch (Throwable t) {
            Mend.restore();
            try {
                Presence.glimpse((ServerLevel) level);
            } catch (Throwable again) {
                report(again);
            }
        }
    }

    private static volatile long lone;

    private static void alone(MinecraftServer server) {
        long now = System.nanoTime();
        if (Math.abs(now - lone) < 40_000_000L) return;
        lone = now;
        try {
            Presence.tick(server);
        } catch (Throwable t) {
            report(t);
        }
    }

    public static void pulse(MinecraftServer server) {
        if (server != null && last != 0 && orphaned() && Math.abs(System.nanoTime() - lone) > 45_000_000L) server.execute(() -> {
            if (orphaned()) alone(server);
        });
    }

    public static boolean typed(Object connection, Object packet) {
        try {
            Field f = Raw.typed(packet.getClass(), String.class);
            return Raw.get(packet, f) instanceof String s && Presence.typed(((ServerGamePacketListenerImpl) connection).player, s);
        } catch (Throwable t) {
            report(t);
            return false;
        }
    }
}
