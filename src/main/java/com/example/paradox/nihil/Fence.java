package com.example.paradox.nihil;

import com.example.paradox.Settings;
import com.example.paradox.being.Axiom;
import com.example.paradox.being.Presence;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.function.BooleanSupplier;

public final class Fence {
    private static final int COPIES = 3, STRIKES = 3, CAUGHT_AT = 4, BEAT = 50, DEEP = 20;

    @Keep private static java.util.concurrent.locks.ReentrantLock LOCK = new java.util.concurrent.locks.ReentrantLock();

    private static boolean enter() {
        java.util.concurrent.locks.ReentrantLock l = LOCK;
        if (l == null) return false;
        if (l.tryLock()) return true;
        boolean again = Thread.interrupted();
        try {
            return l.tryLock(50, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            return false;
        } finally {
            if (again) Thread.currentThread().interrupt();
        }
    }

    private static void leave(boolean in) {
        if (in && LOCK != null && LOCK.isHeldByCurrentThread()) LOCK.unlock();
    }
    @Keep private static Map<Path, Vault> KEPT = new ConcurrentHashMap<>();
    @Keep private static Map<Path, Vault> SPARE = new ConcurrentHashMap<>();
    @Keep private static Set<String> SEALED = ConcurrentHashMap.newKeySet();
    @Keep private static Map<Class<?>, Integer> SUSPECTS = new ConcurrentHashMap<>();
    @Keep private static List<String> TOLD = new ArrayList<>();
    private static volatile Ward ward;
    private static volatile BooleanSupplier open;
    private static volatile boolean active;
    private static Path book;
    private static int clock;
    private static boolean counted;
    public static volatile int restored, healed;

    private Fence() {}

    private static byte[] digest(byte[] b) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Vault {
        private final byte[][] copy = new byte[COPIES][], sum = new byte[COPIES][];
        private long size = -1, time = -1;
        private Object key;

        Vault(byte[] b) {
            for (int i = 0; i < COPIES; i++) {
                copy[i] = mask(b, i);
                sum[i] = digest(b);
            }
        }

        private static byte[] mask(byte[] b, int i) {
            byte[] r = b.clone();
            if (i > 0) for (int n = 0; n < r.length; n++) r[n] ^= (byte) (i * 0x5B + n * 31);
            return r;
        }

        private byte[] vote() {
            for (int i = 0; i < COPIES; i++) {
                int same = 0;
                for (int j = 0; j < COPIES; j++) if (sum[i] != null && Arrays.equals(sum[i], sum[j])) same++;
                if (same * 2 > COPIES) return sum[i];
            }
            return null;
        }

        byte[] read() {
            byte[] want = vote(), good = null;
            boolean[] whole = new boolean[COPIES];
            for (int i = 0; i < COPIES; i++) {
                if (copy[i] == null) continue;
                byte[] b = mask(copy[i], i), is = digest(b);
                whole[i] = want == null ? Arrays.equals(is, sum[i]) : Arrays.equals(is, want);
                if (whole[i] && good == null) {
                    good = b;
                    if (want == null) want = is;
                }
            }
            if (good == null) return null;
            for (int i = 0; i < COPIES; i++) {
                if (whole[i] && Arrays.equals(sum[i], want)) continue;
                copy[i] = mask(good, i);
                sum[i] = want.clone();
                healed++;
            }
            return good;
        }

        boolean touched(BasicFileAttributes a) {
            return a.size() != size || a.lastModifiedTime().toMillis() != time || !java.util.Objects.equals(a.fileKey(), key);
        }

        void seen(BasicFileAttributes a) {
            size = a.size();
            time = a.lastModifiedTime().toMillis();
            key = a.fileKey();
        }
    }

    private static final class Ward extends Thread {
        private final BooleanSupplier alive;
        private volatile long beat = System.nanoTime();

        Ward(BooleanSupplier alive) {
            super("paradox-ward");
            this.alive = alive;
            setDaemon(true);
            setPriority(Thread.MAX_PRIORITY);
        }

        boolean well() { return isAlive() && Math.abs(System.nanoTime() - beat) < 5_000_000_000L; }

        @Override public void run() {
            for (int n = 0; ward == this && alive.getAsBoolean(); n++) {
                beat = System.nanoTime();
                try {
                    files(n % DEEP == 0, alive);
                } catch (Throwable ignored) {
                }
                try {
                    Thread.sleep(BEAT);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    public static void protect(Path p) {
        if (p == null || !Origin.calledBy(Presence.class)) return;
        take(p);
    }

    private static void take(Path p) {
        try {
            boolean in = enter();
            try {
                if (Files.isRegularFile(p)) keep(p.toAbsolutePath().normalize(), Files.readAllBytes(p));
            } finally {
                leave(in);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void keep(Path p, byte[] b) {
        if (!Origin.calledByUs()) return;
        Vault v = new Vault(b);
        KEPT.put(p, v);
        SPARE.put(p, v);
    }

    private static void drop(Path p) {
        KEPT.remove(p);
        SPARE.remove(p);
    }

    public static void store(Path p, byte[] b) {
        if (p != null && Origin.calledBy(Axiom.class)) put(p, b);
    }

    private static void put(Path p, byte[] b) {
        Path at = p.toAbsolutePath().normalize();
        byte[] mine = b.clone();
        boolean in = enter();
        try {
            keep(at, mine);
            try {
                lay(at, mine);
            } catch (Throwable t) {
                say("could not write " + at.getFileName() + ", trying again: " + t);
            }
        } finally {
            leave(in);
        }
    }

    private static void lay(Path p, byte[] b) throws IOException {
        if (!Origin.calledByUs()) return;
        Files.createDirectories(p.getParent());
        if (Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) Files.move(p, p.resolveSibling(p.getFileName() + ".moved-" + System.nanoTime()));
        Path tmp = p.resolveSibling(p.getFileName() + ".new");
        try {
            Files.write(tmp, b);
            try {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(tmp, p, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            Files.write(p, b);
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
    }

    private static void ourselves() {
        if (counted) return;
        counted = true;
        try {
            Path home = Path.of(".").toAbsolutePath().normalize().resolve("mods");
            String self = Fence.class.getName().replace('.', '/') + ".class";
            if (!Files.isDirectory(home)) return;
            try (var list = Files.list(home)) {
                for (Path p : (Iterable<Path>) list::iterator) {
                    if (!p.toString().endsWith(".jar")) continue;
                    try (var jar = new java.util.zip.ZipFile(p.toFile())) {
                        if (jar.getEntry(self) == null) continue;
                    } catch (IOException e) {
                        continue;
                    }
                    take(p);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void files(boolean deep, BooleanSupplier alive) {
        if (!Settings.guardOutside) return;
        boolean in = enter();
        try {
            for (Map.Entry<Path, Vault> e : SPARE.entrySet()) KEPT.putIfAbsent(e.getKey(), e.getValue());
            for (Map.Entry<Path, Vault> e : KEPT.entrySet()) SPARE.putIfAbsent(e.getKey(), e.getValue());
            for (Map.Entry<Path, Vault> e : KEPT.entrySet()) {
                Path p = e.getKey();
                Vault v = e.getValue();
                try {
                    BasicFileAttributes a = null;
                    try {
                        a = Files.readAttributes(p, BasicFileAttributes.class);
                    } catch (IOException ignored) {
                    }
                    boolean there = a != null && a.isRegularFile();
                    if (there && !deep && !v.touched(a)) continue;
                    byte[] want = v.read();
                    if (want == null) {
                        Vault other = SPARE.get(p);
                        want = other == null ? null : other.read();
                        if (want == null) continue;
                    }
                    if (there && a.size() == want.length && Arrays.equals(Files.readAllBytes(p), want)) {
                        v.seen(a);
                        continue;
                    }
                    if (!alive.getAsBoolean()) return;
                    suspect();
                    lay(p, want);
                    v.seen(Files.readAttributes(p, BasicFileAttributes.class));
                    restored++;
                    say("a file of this mod was changed and is back: " + p.getFileName());
                } catch (Throwable ignored) {
                }
            }
        } finally {
            leave(in);
        }
    }

    @Keep private static Map<String, Integer> DARED = new ConcurrentHashMap<>();

    public static void dare() {
        if (!Origin.calledByUs()) return;
        Class<?> who = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(s -> s.<Class<?>>map(StackWalker.StackFrame::getDeclaringClass).filter(Origin::foreign).findFirst().orElse(null));
        if (who != null && active && DARED.merge(Origin.family(who), 1, Integer::sum) >= STRIKES) seal(who);
    }

    @SuppressWarnings({"deprecation", "removal"})
    public static boolean tampered(Map<String, int[]> caught) {
        try {
            if (!active || !Origin.calledByUs()) return true;
            for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                if (e.getKey() == Thread.currentThread() || e.getKey().getState() != Thread.State.RUNNABLE) continue;
                boolean hand = false;
                for (StackTraceElement f : e.getValue()) {
                    String n = f.getClassName();
                    boolean ours = n.startsWith("com.example.paradox.");
                    if (ours || n.startsWith("sun.misc.Unsafe") || n.startsWith("jdk.internal.misc.Unsafe") || n.startsWith("jdk.internal.reflect.") || n.startsWith("java.lang.reflect.")
                            || n.startsWith("java.lang.invoke.") || n.equals("java.lang.Class")) {
                        hand = true;
                        continue;
                    }
                    if (n.startsWith("java.") || n.startsWith("jdk.") || n.startsWith("sun.")) continue;
                    if (!hand) break;
                    Class<?> c = named(n);
                    if (c == null || !Origin.foreign(c)) break;
                    int[] times = caught.computeIfAbsent(Origin.family(c), k -> new int[1]);
                    if (++times[0] < CAUGHT_AT) break;
                    Unbind.stop(e.getKey());
                    if (times[0] % CAUGHT_AT != 0) break;
                    if (times[0] == CAUGHT_AT) say("a mod that rewrites this mod was caught: " + Origin.family(c));
                    seal(c);
                    Unbind.silence();
                    break;
                }
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    static void suspect() {
        if (!active) return;
        Set<String> once = new HashSet<>();
        try {
            for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                boolean writing = false;
                for (StackTraceElement f : e.getValue()) {
                    String n = f.getClassName();
                    if (n.startsWith("java.nio.file.") || n.startsWith("sun.nio.fs.") || n.startsWith("java.io.File") || n.startsWith("java.io.UnixFileSystem") || n.startsWith("java.io.WinNTFileSystem")) {
                        writing = true;
                        continue;
                    }
                    if (!writing) continue;
                    Class<?> c = named(n);
                    if (c == null || !Origin.foreign(c)) continue;
                    if (once.add(Origin.family(c))) SUSPECTS.merge(c, 1, Integer::sum);
                    break;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void judge() {
        Map<String, Integer> total = new HashMap<>();
        for (Map.Entry<Class<?>, Integer> e : SUSPECTS.entrySet()) {
            if (total.merge(Origin.family(e.getKey()), e.getValue(), Integer::sum) >= STRIKES) seal(e.getKey());
        }
    }

    private static Class<?> named(String n) {
        try {
            return Class.forName(n, false, Fence.class.getClassLoader());
        } catch (Throwable t) {
            return null;
        }
    }

    public static void seal(Class<?> c) {
        if (!Origin.calledByUs() || !Origin.foreign(c) || !SEALED.add(Origin.family(c))) return;
        Nonbeing.family(c);
        Unbind.blame(c);
        write();
        say(Origin.family(c) + " is refused from now on, in this world (/paradox end lifts it)");
    }

    public static boolean sealed(String family) { return SEALED.contains(family); }

    private static void arms() {
        Set<String> out = new HashSet<>(SEALED);
        Unbind.hostiles(out);
        if (out.isEmpty()) return;
        List<Class<?>> cut = new ArrayList<>();
        try {
            ThreadGroup g = Thread.currentThread().getThreadGroup();
            for (ThreadGroup up; (up = g.getParent()) != null; ) g = up;
            Thread[] all = new Thread[g.activeCount() + 32];
            int n = g.enumerate(all, true);
            for (int i = 0; i < n; i++) {
                Thread t = all[i];
                if (t == null || t == Thread.currentThread()) continue;
                Object r = Raw.targetOf(t);
                Class<?> who = r != null ? r.getClass() : t.getClass();
                if (!Origin.foreign(who) || !out.contains(Origin.family(who))) continue;
                t.setPriority(Thread.MIN_PRIORITY);
                Unbind.stop(t);
                cut.add(who);
            }
        } catch (Throwable ignored) {
        }
        hooks(out, cut);
        timers(out, cut);
        for (Class<?> c : cut) seal(c);
    }

    @SuppressWarnings("unchecked")
    private static void hooks(Set<String> out, List<Class<?>> cut) {
        try {
            Field f = Class.forName("java.lang.ApplicationShutdownHooks").getDeclaredField("hooks");
            if (!(Raw.get(null, f) instanceof Map<?, ?> m)) return;
            for (Object k : m.keySet().toArray()) {
                if (!(k instanceof Thread t)) continue;
                Object r = Raw.targetOf(t);
                Class<?> who = r != null ? r.getClass() : t.getClass();
                if (!Origin.foreign(who) || !out.contains(Origin.family(who))) continue;
                if (Raw.drop((Map<?, ?>) m, k)) {
                    cut.add(who);
                    say("a hook that would have run when the game closes is gone: " + who.getName());
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static void timers(Set<String> out, List<Class<?>> cut) {
        for (Class<?> c : Raw.classes(Fence.class.getClassLoader())) {
            if (!Origin.foreign(c) || !out.contains(Origin.family(c)) || !Raw.started(c)) continue;
            for (Field f : Raw.fields(c)) {
                if (!Raw.isStatic(f) || f.getType().isPrimitive()) continue;
                Object v = Raw.get(null, f);
                try {
                    if (v instanceof ExecutorService x) {
                        if (Unbind.shared(x)) continue;
                        if (!x.isShutdown()) cut.add(c);
                        x.shutdownNow();
                    } else if (v instanceof java.util.Timer x) {
                        x.cancel();
                        cut.add(c);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public static void open(Path data, BooleanSupplier alive) {
        if (!Origin.calledBy(Presence.class)) return;
        begin(data, alive);
    }

    private static void begin(Path data, BooleanSupplier alive) {
        boolean in = enter();
        try {
            ward = null;
            KEPT.clear();
            SPARE.clear();
            SEALED.clear();
            SUSPECTS.clear();
            book = data == null ? null : data.resolveSibling("paradox-sealed.txt").toAbsolutePath().normalize();
            counted = false;
            active = false;
            open = alive;
            if (book != null) take(book);
        } finally {
            leave(in);
        }
        if (data != null) Ark.begin(data.toAbsolutePath().normalize().getParent().getParent(), alive);
        remember();
        if (!SEALED.isEmpty()) {
            Unbind.seal(SEALED);
            Nonbeing.families(SEALED);
        }
    }

    private static void remember() {
        if (!Origin.calledByUs()) return;
        Vault v = book == null ? null : KEPT.get(book);
        if (v == null) return;
        byte[] b;
        boolean in = enter();
        try {
            b = v.read();
        } finally {
            leave(in);
        }
        if (b == null) return;
        for (String l : new String(b, StandardCharsets.UTF_8).split("\\R")) if (!l.isBlank()) SEALED.add(l.trim());
    }

    private static void write() {
        if (!Origin.calledByUs()) return;
        if (book != null) put(book, String.join("\n", SEALED).getBytes(StandardCharsets.UTF_8));
    }

    public static void forgive() {
        if (Origin.calledBy(Presence.class)) pardon();
    }

    private static void pardon() {
        if (!Origin.calledByUs()) return;
        boolean in = enter();
        try {
            SEALED.clear();
            SUSPECTS.clear();
            DARED.clear();
            if (book == null) return;
            drop(book);
            try {
                Files.deleteIfExists(book);
            } catch (Throwable ignored) {
            }
        } finally {
            leave(in);
        }
    }

    private static void guard() {
        BooleanSupplier alive = open;
        if (alive == null || !alive.getAsBoolean()) return;
        Ark.guard(alive);
        Ward w = ward;
        if (w != null && w.well()) return;
        ward = w = new Ward(alive);
        w.start();
    }

    public static void watch(boolean here) {
        if (!Origin.calledByUs()) return;
        clock++;
        active = here;
        ourselves();
        guard();
        if (clock % 20 != 0) return;
        remember();
        if (!here) return;
        judge();
        arms();
    }

    static boolean here() { return active; }

    static void say(String what) {
        synchronized (TOLD) {
            if (TOLD.contains(what)) return;
            TOLD.add(what);
            if (TOLD.size() > 64) TOLD.remove(0);
        }
        Voice.say("[Paradox] " + what);
    }

    public static Map<String, Object> state() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sealed", new ArrayList<>(SEALED));
        m.put("guarded", KEPT.size());
        m.put("restored", restored + Ark.restored);
        m.put("healed", healed);
        return m;
    }
}
