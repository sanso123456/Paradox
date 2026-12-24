package com.example.paradox.being;

import com.example.paradox.nihil.Fence;
import com.example.paradox.nihil.Keep;
import com.example.paradox.nihil.Mend;
import com.example.paradox.nihil.Origin;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class Axiom {
    private static final int N = 12;
    static final int VERSION = 0, ACTIVE = 1, AGE = 2, X = 3, Y = 4, Z = 5, WHERE = 6, AIM_X = 7, AIM_Y = 8, AIM_Z = 9, HIT = 10, SUM = 11;
    private static final long KEY = 0x9E3779B97F4A7C15L;

    private static volatile long[] here = new long[N];
    private static volatile byte[] there = pack(new long[N]);
    private static Path file;

    private Axiom() {}

    private static long sum(long[] v) {
        long s = KEY;
        for (int i = 0; i < SUM; i++) s = Long.rotateLeft(s ^ v[i], 23) * KEY + i;
        return s;
    }

    private static byte[] pack(long[] v) {
        ByteBuffer b = ByteBuffer.allocate(N * 8);
        for (int i = 0; i < N; i++) b.putLong(~Long.rotateLeft(v[i], i + 7));
        return b.array();
    }

    private static long[] unpack(byte[] a) {
        if (a == null || a.length != N * 8) return null;
        ByteBuffer b = ByteBuffer.wrap(a);
        long[] v = new long[N];
        for (int i = 0; i < N; i++) v[i] = Long.rotateRight(~b.getLong(), i + 7);
        return whole(v) ? v : null;
    }

    private static boolean whole(long[] v) {
        return v != null && v.length == N && v[SUM] == sum(v) && v[VERSION] > 0;
    }

    private static long[] read() {
        long[] a = here, b = unpack(there), c = Mend.being();
        if (!whole(a)) a = null;
        if (!whole(c)) c = null;
        if (a != null && (Arrays.equals(a, b) || Arrays.equals(a, c))) return a;
        if (b != null && Arrays.equals(b, c)) return b;
        if (c != null) return c;
        if (a != null || b != null) return a == null ? b : b == null || a[VERSION] >= b[VERSION] ? a : b;
        try {
            if (file != null && Files.exists(file)) return unpack(Files.readAllBytes(file));
        } catch (Exception ignored) {
        }
        return null;
    }

    @Keep private static java.util.concurrent.locks.ReentrantLock LOCK = new java.util.concurrent.locks.ReentrantLock();

    private static void alone(Runnable r) {
        java.util.concurrent.locks.ReentrantLock l = LOCK;
        boolean got = false;
        try {
            boolean again = Thread.interrupted();
            got = l != null && (l.tryLock() || l.tryLock(5, java.util.concurrent.TimeUnit.MILLISECONDS));
            if (again) Thread.currentThread().interrupt();
        } catch (InterruptedException ignored) {
        }
        try {
            r.run();
        } finally {
            if (got) l.unlock();
        }
    }

    static long[] blank() {
        long[] v = new long[N];
        v[VERSION] = 1;
        v[SUM] = sum(v);
        return v;
    }

    static long[] look() {
        long[][] v = new long[1][];
        alone(() -> v[0] = read());
        return v[0];
    }

    static void lay(long[] v) {
        alone(() -> {
            here = v.clone();
            there = pack(v);
            Mend.being(v);
        });
    }

    static boolean follows(long[] t, long[] c, long millis) {
        if (Arrays.equals(t, c)) return true;
        long n = c[VERSION] - t[VERSION], d = c[AGE] - t[AGE];
        if (n <= 0 || n > 1 << 20 || c[ACTIVE] != t[ACTIVE] || c[ACTIVE] != 1 || c[WHERE] != t[WHERE]) return false;
        if (d < 0 || d > 200 + millis) return false;
        double x = d(c[X]) - d(t[X]), y = d(c[Y]) - d(t[Y]), z = d(c[Z]) - d(t[Z]);
        return Math.sqrt(x * x + y * y + z * z) <= 0.4 * d + 1.0E-9;
    }

    private static long[] next(java.util.function.Consumer<long[]> how) {
        long[] now = read();
        long[] v = now == null ? new long[N] : now.clone();
        how.accept(v);
        v[VERSION]++;
        v[SUM] = sum(v);
        return v;
    }

    private static void change(java.util.function.Consumer<long[]> how) {
        if (!Origin.calledBy(Axiom.class)) return;
        alone(() -> {
            long[] v = next(how);
            here = v;
            there = pack(v);
            Mend.being(v);
        });
    }

    private static void save() {
        byte[] now = there;
        if (file != null && now != null) Fence.store(file, now);
    }

    public static boolean open(Path f, Object server, java.util.function.BooleanSupplier alive) {
        if (!Origin.calledBy(Presence.class)) return false;
        long[] v = null;
        try {
            if (Files.exists(f)) v = unpack(Files.readAllBytes(f));
        } catch (Exception ignored) {
        }
        if (v == null) v = blank();
        if (!Heart.open(server, alive, v)) return false;
        file = f;
        lay(v);
        return true;
    }

    public static void tend(Path f, Object server, java.util.function.BooleanSupplier alive) {
        if (!Origin.calledBy(Presence.class)) return;
        file = f;
        Heart.keep(server, alive);
        Heart.sync();
    }

    private static boolean finite(double x, double y, double z) {
        return Math.abs(x) < 3.2E7 && Math.abs(y) < 1.0E5 && Math.abs(z) < 3.2E7;
    }

    public static void begin(double x, double y, double z, long where) {
        if (!Origin.calledBy(Presence.class) || !finite(x, y, z)) return;
        if (Heart.ask(Heart.BEGIN, next(v -> {
            v[ACTIVE] = 1;
            v[AGE] = 0;
            v[WHERE] = where;
            v[HIT] = Long.MIN_VALUE / 2;
            place(v, x, y, z);
        }), null)) save();
    }

    public static boolean end() {
        if (!Origin.calledBy(Presence.class)) {
            Fence.dare();
            return false;
        }
        if (!Heart.ask(Heart.END, next(v -> v[ACTIVE] = 0), null)) return false;
        save();
        return true;
    }

    public static void step(double x, double y, double z) {
        if (!Origin.calledBy(Presence.class)) return;
        boolean somewhere = finite(x, y, z);
        change(v -> {
            v[AGE]++;
            if (somewhere) place(v, x, y, z);
        });
        if (age() % 20 == 1) save();
    }

    public static void settle() { Heart.sync(); }

    public static void struckAt(double x, double y, double z) {
        if (!Origin.calledBy(Presence.class)) return;
        change(v -> {
            v[AIM_X] = Double.doubleToLongBits(x);
            v[AIM_Y] = Double.doubleToLongBits(y);
            v[AIM_Z] = Double.doubleToLongBits(z);
            v[HIT] = v[AGE];
        });
    }

    public static void move(double x, double y, double z, long where) {
        if (!Origin.calledBy(Presence.class)) {
            Fence.dare();
            return;
        }
        if (!finite(x, y, z)) return;
        Heart.ask(Heart.MOVE, next(v -> {
            v[WHERE] = where;
            place(v, x, y, z);
        }), null);
    }

    private static void place(long[] v, double x, double y, double z) {
        v[X] = Double.doubleToLongBits(x);
        v[Y] = Double.doubleToLongBits(y);
        v[Z] = Double.doubleToLongBits(z);
    }

    public record View(boolean active, long age, double x, double y, double z, long where,
                       double aimX, double aimY, double aimZ, long hit) {}

    @Keep private static View NOTHING = new View(false, 0, 0, 0, 0, 0, 0, 0, 0, Long.MIN_VALUE / 2);

    public static View view() {
        long[] v = read();
        if (v == null) return NOTHING;
        return new View(v[ACTIVE] == 1, v[AGE], d(v[X]), d(v[Y]), d(v[Z]), v[WHERE], d(v[AIM_X]), d(v[AIM_Y]), d(v[AIM_Z]), v[HIT]);
    }

    private static double d(long l) { return Double.longBitsToDouble(l); }

    public static boolean active() {
        long[] v = read();
        return v != null && v[ACTIVE] == 1;
    }

    public static long age() {
        long[] v = read();
        return v == null ? 0 : v[AGE];
    }

    public static long where(String dimension) {
        long h = 1125899906842597L;
        for (int i = 0; i < dimension.length(); i++) h = 31 * h + dimension.charAt(i);
        return h;
    }
}
