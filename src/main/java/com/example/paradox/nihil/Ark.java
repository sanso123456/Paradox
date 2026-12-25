package com.example.paradox.nihil;

import com.example.paradox.Settings;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipFile;

final class Ark {
    private static final int REGION = 0, JAR = 1, SMALL = 2, SPILL = 3;
    private static final int PAUSE = 100, HEAD = 8192, SECTOR = 4096;
    private static final long FIND = 5_000_000_000L, AGAIN = 3_000_000_000L, HOLD = 1_000_000_000L, STUCK = 60_000_000_000L;
    private static final long WORLD = 1L << 30, JARS = 1L << 29, SPARE = 2L << 30, TINY = 16L << 20;
    private static final String KEEP = ".keep", MARK = "attacked";

    @Keep private static Object GATE = new Object();
    @Keep private static Map<Path, Mark> MARKS = new ConcurrentHashMap<>();
    private static volatile Keeper keeper;
    private static volatile Path root;
    private static volatile Path world, home;
    private static FileChannel channel;
    private static FileLock lock;
    static volatile int restored;

    private Ark() {}

    private static final class Mark {
        final Path path, link, copy;
        final int kind;
        Object key;
        long size = -1, time = -1, last = -1, gone, odd, copied, held;
        int chunks, broken;
        boolean linked, whole, loose;

        Mark(Path path, Path link, Path copy, int kind) {
            this.path = path;
            this.link = link;
            this.copy = copy;
            this.kind = kind;
        }

        boolean same(BasicFileAttributes a) {
            return a.size() == size && a.lastModifiedTime().toMillis() == time && Objects.equals(a.fileKey(), key);
        }

        void seen(BasicFileAttributes a) {
            size = a.size();
            time = a.lastModifiedTime().toMillis();
            key = a.fileKey();
            gone = odd = 0;
        }
    }

    private static final class Keeper extends Thread {
        private final BooleanSupplier alive;
        private final boolean fresh;
        private volatile long beat = System.nanoTime();
        private long found;
        boolean busy;

        Keeper(BooleanSupplier alive, boolean fresh) {
            super("paradox-ark");
            this.alive = alive;
            this.fresh = fresh;
            setDaemon(true);
        }

        boolean on() {
            beat = System.nanoTime();
            return keeper == this && alive.getAsBoolean();
        }

        @Override public void run() {
            synchronized (GATE) {
                try {
                    if (fresh) {
                        settle();
                        MARKS.clear();
                        claim();
                    }
                } catch (Throwable t) {
                    Fence.say("world data cannot be kept safe: " + t);
                }
                while (on()) {
                    long from = System.nanoTime();
                    Thread.interrupted();
                    busy = false;
                    try {
                        if (Settings.guardOutside && root != null) pass(this);
                    } catch (Throwable ignored) {
                    }
                    try {
                        Thread.sleep(busy ? PAUSE : Math.min(1000, Math.max(PAUSE, (System.nanoTime() - from) / 100_000)));
                    } catch (InterruptedException ignored) {
                    }
                }
                Keeper next = keeper;
                if (next == this || next == null) settle();
            }
        }
    }

    static void begin(Path save, BooleanSupplier alive) {
        if (!Origin.calledByUs()) return;
        if (save == null || alive == null) return;
        world = save;
        home = Path.of(".").toAbsolutePath().normalize();
        Keeper k = new Keeper(alive, true);
        keeper = k;
        k.start();
    }

    static void guard(BooleanSupplier alive) {
        if (!Origin.calledByUs()) return;
        Keeper k = keeper;
        if (k == null || k.isAlive() && Math.abs(System.nanoTime() - k.beat) < STUCK || !alive.getAsBoolean()) return;
        k = new Keeper(alive, false);
        keeper = k;
        k.start();
    }

    private static void claim() throws IOException {
        for (int i = 0; i < 4; i++) {
            Path p = home.resolve(i == 0 ? "paradox-vault" : "paradox-vault-" + i);
            Files.createDirectories(p);
            FileChannel c = FileChannel.open(p.resolve("lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            FileLock l = null;
            try {
                l = c.tryLock();
            } catch (Exception ignored) {
            }
            if (l == null) {
                c.close();
                continue;
            }
            clear(p);
            channel = c;
            lock = l;
            root = p;
            return;
        }
        throw new IOException("no free vault");
    }

    private static void clear(Path p) throws IOException {
        if (!Origin.calledByUs()) return;
        Path links = p.resolve("links");
        if (Files.exists(p.resolve(MARK), LinkOption.NOFOLLOW_LINKS) && Files.isDirectory(links, LinkOption.NOFOLLOW_LINKS)) {
            Path to = p.resolveSibling("paradox-rescue-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")));
            Files.move(links, to);
            Fence.say("files were attacked; what they looked like is kept in " + to.getFileName());
        }
        wipe(links);
        wipe(p.resolve("copies"));
        Files.deleteIfExists(p.resolve(MARK));
    }

    private static void wipe(Path p) throws IOException {
        if (!Origin.calledByUs()) return;
        if (!Files.isDirectory(p, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(p);
            return;
        }
        Files.walkFileTree(p, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                Files.deleteIfExists(f);
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                Files.deleteIfExists(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static void settle() {
        Path p = root;
        root = null;
        if (p == null) return;
        try {
            clear(p);
        } catch (Throwable ignored) {
        }
        try {
            if (lock != null) lock.release();
            if (channel != null) channel.close();
            Files.deleteIfExists(p.resolve("lock"));
            Files.deleteIfExists(p);
        } catch (Throwable ignored) {
        }
        lock = null;
        channel = null;
    }

    private static int kind(Path rel, boolean mods) {
        String n = rel.getFileName().toString().toLowerCase(Locale.ROOT);
        if (mods) return n.endsWith(".jar") ? JAR : -1;
        if (n.endsWith(".mca")) return REGION;
        if (n.endsWith(".mcc")) return SPILL;
        if (n.startsWith("paradox")) return -1;
        String top = rel.getName(0).toString(), in = rel.getNameCount() > 1 ? rel.getParent().getFileName().toString() : "";
        if (n.endsWith(".dat")) return n.equals("level.dat") || in.equals("playerdata") || in.equals("data") ? SMALL : -1;
        return n.endsWith(".json") && (top.equals("stats") || top.equals("advancements")) ? SMALL : -1;
    }

    private static void find(Path from, String name, boolean mods) throws IOException {
        Path links = root.resolve("links").resolve(name), copies = root.resolve("copies").resolve(name);
        if (Files.isDirectory(from)) {
            Files.walkFileTree(from, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                    if (ROOMS.size() < 512) ROOMS.put(d, turned(d));
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    if (a.isRegularFile()) note(from, from.relativize(f), links, copies, mods);
                    return FileVisitResult.CONTINUE;
                }

                @Override public FileVisitResult visitFileFailed(Path f, IOException e) { return FileVisitResult.CONTINUE; }

                @Override public FileVisitResult postVisitDirectory(Path d, IOException e) { return FileVisitResult.CONTINUE; }
            });
        }
        if (!Files.isDirectory(links)) return;
        Files.walkFileTree(links, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                String s = links.relativize(f).toString();
                if (!s.endsWith(KEEP)) return FileVisitResult.CONTINUE;
                Mark m = note(from, Path.of(s.substring(0, s.length() - KEEP.length())), links, copies, mods);
                if (m != null && !m.linked) {
                    m.linked = true;
                    m.seen(a);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFileFailed(Path f, IOException e) { return FileVisitResult.CONTINUE; }

            @Override public FileVisitResult postVisitDirectory(Path d, IOException e) { return FileVisitResult.CONTINUE; }
        });
    }

    private static Mark note(Path from, Path rel, Path links, Path copies, boolean mods) {
        int kind = kind(rel, mods);
        if (kind < 0) return null;
        String to = rel + KEEP;
        return MARKS.computeIfAbsent(from.resolve(rel), p -> new Mark(p, links.resolve(to), copies.resolve(to), kind));
    }

    private static void pass(Keeper k) throws IOException {
        long now = System.nanoTime();
        if (k.found == 0 || now - k.found > FIND || now - k.found > SOON && moved()) {
            ROOMS.clear();
            find(world, "world", false);
            find(home.resolve("mods"), "mods", true);
            k.found = now;
        }
        long[] used = new long[2];
        for (Mark m : MARKS.values()) used[m.kind == JAR ? 1 : 0] += m.held;
        boolean[] asked = new boolean[1];
        for (Mark m : MARKS.values()) {
            if (!k.on()) return;
            try {
                check(m, k, used, asked);
            } catch (Exception ignored) {
            }
        }
    }

    private static final long SOON = 200_000_000L;
    @Keep private static Map<Path, Long> ROOMS = new ConcurrentHashMap<>();

    private static long turned(Path d) {
        BasicFileAttributes a = at(d);
        return a == null ? 0 : a.lastModifiedTime().to(java.util.concurrent.TimeUnit.NANOSECONDS);
    }

    private static boolean moved() {
        for (Map.Entry<Path, Long> e : ROOMS.entrySet()) if (turned(e.getKey()) != e.getValue()) return true;
        return false;
    }

    private static BasicFileAttributes at(Path p) {
        try {
            return Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (IOException e) {
            return null;
        }
    }

    private static void check(Mark m, Keeper k, long[] used, boolean[] asked) throws IOException {
        long now = System.nanoTime();
        BasicFileAttributes a = at(m.path);
        if (a == null || !a.isRegularFile()) {
            if (!m.linked && !m.whole) {
                MARKS.remove(m.path);
                return;
            }
            k.busy = true;
            if (m.gone == 0) {
                m.gone = now;
                if (m.kind != SPILL && !asked[0]) {
                    asked[0] = true;
                    Fence.suspect();
                }
                return;
            }
            if (m.kind == SMALL && now - m.gone < HOLD) return;
            back(m, k);
            return;
        }
        m.gone = 0;
        if (!m.same(a)) {
            int[] is = weigh(m, m.path, a);
            if (is == null) {
                k.busy = true;
                if (m.odd == 0) m.odd = now;
                if (now - m.odd >= (m.kind == REGION ? HOLD / 5 : HOLD)) back(m, k);
                return;
            }
            if (m.linked && !twin(m)) {
                m.linked = false;
                if (m.kind == REGION) m.whole = m.loose = false;
            }
            m.chunks = is[0];
            m.broken = is[1];
            if (is[1] == 0) m.loose = false;
            m.seen(a);
        }
        if (!m.linked || !Files.exists(m.link, LinkOption.NOFOLLOW_LINKS)) link(m);
        copy(m, a, now, used);
    }

    private static boolean twin(Mark m) {
        try {
            return Files.isSameFile(m.path, m.link);
        } catch (IOException e) {
            return false;
        }
    }

    private static void back(Mark m, Keeper k) throws IOException {
        BasicFileAttributes l = at(m.link), c = at(m.copy);
        boolean link = l != null && l.isRegularFile() && weigh(m, m.link, l) != null;
        boolean copy = !link && m.whole && c != null && c.isRegularFile() && c.size() == m.held;
        BasicFileAttributes a = at(m.path);
        if (!link && !copy) {
            Fence.say("a file was damaged and there is no copy of it: " + m.path.getFileName());
            if (a == null || !a.isRegularFile()) {
                MARKS.remove(m.path);
                return;
            }
            m.chunks = 0;
            m.broken = Integer.MAX_VALUE;
            m.seen(a);
            return;
        }
        if (!k.on()) return;
        Files.createDirectories(m.path.getParent());
        if (a != null && !a.isRegularFile()) Files.move(m.path, m.path.resolveSibling(m.path.getFileName() + ".moved-" + System.nanoTime()));
        if (copy && a != null && a.isRegularFile() && twin(m)) {
            pour(m.copy, m.path);
            m.loose = true;
        } else {
            Path tmp = m.path.resolveSibling(m.path.getFileName() + ".new-" + System.nanoTime());
            try {
                if (link) Files.createLink(tmp, m.link);
                else Files.copy(m.copy, tmp);
                Files.move(tmp, m.path, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(tmp);
            }
            m.linked = link;
        }
        BasicFileAttributes now = Files.readAttributes(m.path, BasicFileAttributes.class);
        m.size = -1;
        int[] is = weigh(m, m.path, now);
        m.chunks = is == null ? 0 : is[0];
        m.broken = is == null ? 0 : is[1];
        m.seen(now);
        if (m.kind == SPILL) return;
        restored++;
        Path mark = root.resolve(MARK);
        if (!Files.exists(mark)) Files.createFile(mark);
        if (restored <= 10) Fence.say("a file was deleted or damaged and is back: " + m.path.getFileName());
    }

    private static void pour(Path from, Path to) throws IOException {
        if (!Origin.calledByUs()) return;
        try (FileChannel in = FileChannel.open(from, StandardOpenOption.READ); FileChannel out = FileChannel.open(to, StandardOpenOption.WRITE)) {
            long size = in.size();
            for (long n = 0; n < size; ) n += in.transferTo(n, size - n, out.position(n));
            out.force(true);
        }
    }

    private static int[] weigh(Mark m, Path p, BasicFileAttributes a) {
        try {
            if (m.kind == JAR) {
                try (ZipFile z = new ZipFile(p.toFile())) {
                    return z.size() > 0 ? new int[2] : null;
                }
            }
            if (m.kind == SMALL) return sound(p, a.size()) ? new int[2] : null;
            if (m.kind == SPILL) return a.size() > 0 ? new int[2] : null;
            if (m.size < 0 && a.size() == 0) return new int[2];
            boolean own = m.size >= 0;
            if (own && a.size() < m.size || a.size() < HEAD) return own && m.chunks > 0 ? null : new int[2];
            int[] is = new int[2];
            try (FileChannel c = FileChannel.open(p, StandardOpenOption.READ)) {
                ByteBuffer head = ByteBuffer.allocate(SECTOR), one = ByteBuffer.allocate(5);
                fill(c, head, 0);
                for (int i = 0; i < 1024; i++) {
                    int where = head.getInt(i * 4);
                    if (where == 0) continue;
                    is[0]++;
                    int first = where >>> 8, many = where & 255;
                    one.clear();
                    fill(c, one, (long) first * SECTOR);
                    int size = one.getInt(0), type = one.get(4) & 127;
                    if (first < 2 || size < 1 || size > many * SECTOR || type < 1 || type > 4 && type != 127) is[1]++;
                }
            }
            if (own && (is[0] * 4 < m.chunks * 3 || is[1] > m.broken && !m.loose)) return null;
            return is;
        } catch (IOException e) {
            return null;
        }
    }

    private static void fill(FileChannel c, ByteBuffer b, long at) throws IOException {
        while (b.hasRemaining()) {
            int n = c.read(b, at + b.position());
            if (n < 0) break;
        }
        while (b.hasRemaining()) b.put((byte) 0);
    }

    private static boolean sound(Path p, long size) throws IOException {
        if (size == 0) return false;
        if (size > TINY) return true;
        byte[] b = Files.readAllBytes(p);
        if (b.length == 0) return false;
        if (b.length > 2 && b[0] == 0x1F && (b[1] & 255) == 0x8B) {
            try (InputStream in = new GZIPInputStream(new java.io.ByteArrayInputStream(b))) {
                in.transferTo(java.io.OutputStream.nullOutputStream());
                return true;
            }
        }
        for (byte x : b) if (x != 0) return true;
        return false;
    }

    private static void link(Mark m) {
        if (!Origin.calledByUs()) return;
        try {
            Files.createDirectories(m.link.getParent());
            Path tmp = m.link.resolveSibling(m.link.getFileName() + ".new");
            Files.deleteIfExists(tmp);
            Files.createLink(tmp, m.path);
            Files.deleteIfExists(m.link);
            Files.move(tmp, m.link);
            m.linked = true;
        } catch (IOException | UnsupportedOperationException e) {
            m.linked = false;
        }
    }

    private static void copy(Mark m, BasicFileAttributes a, long now, long[] used) throws IOException {
        if (!Origin.calledByUs()) return;
        if (m.kind == SPILL || m.whole && m.last == m.time) return;
        boolean small = m.kind == SMALL && a.size() <= TINY;
        if (!small && (!Fence.here() || m.whole && now - m.copied < AGAIN)) return;
        int pot = m.kind == JAR ? 1 : 0;
        if (used[pot] - m.held + a.size() > (pot == 1 ? JARS : WORLD) || Files.getFileStore(root).getUsableSpace() < SPARE + a.size()) return;
        Files.createDirectories(m.copy.getParent());
        Path tmp = m.copy.resolveSibling(m.copy.getFileName() + ".new");
        Files.copy(m.path, tmp, StandardCopyOption.REPLACE_EXISTING);
        BasicFileAttributes b = at(m.path);
        if (b == null || !m.same(b)) {
            Files.deleteIfExists(tmp);
            return;
        }
        Files.move(tmp, m.copy, StandardCopyOption.REPLACE_EXISTING);
        used[pot] += a.size() - m.held;
        m.held = a.size();
        m.last = m.time;
        m.copied = now;
        m.whole = true;
    }
}
