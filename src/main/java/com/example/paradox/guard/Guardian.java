package com.example.paradox.guard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class Guardian {
    private Guardian() {}

    public static void main(String[] args) {
        if (args.length < 1) return;
        Path home = Path.of(args[0]);
        try {
            run(home);
        } catch (Throwable ignored) {
        }
    }

    private static void run(Path home) throws Exception {
        long back = 2000L;
        while (true) {
            if (stopped(home)) return;
            Props p = read(home);
            if (p == null) {
                Thread.sleep(2000L);
                if (stopped(home)) return;
                p = read(home);
                if (p == null) return;
            }
            long pid = p.pid;
            ProcessHandle game = pid > 0 ? ProcessHandle.of(pid).orElse(null) : null;
            if (game != null && game.isAlive()) {
                Agents.into(pid, p.agent, home);
                waitGone(game, home);
                if (stopped(home)) return;
            }
            if (stopped(home)) return;
            long now = System.currentTimeMillis();
            if (now - p.last < 60_000L && p.tries >= 5) {
                Thread.sleep(back);
                back = Math.min(back * 2, 60_000L);
            } else {
                back = 2000L;
            }
            if (stopped(home)) return;
            long fresh = relaunch(p, home);
            if (fresh > 0) {
                write(home, fresh, p.agent, p.cmd, p.dir, now - p.last < 60_000L ? p.tries + 1 : 1);
            } else {
                Thread.sleep(back);
            }
        }
    }

    private static void waitGone(ProcessHandle game, Path home) throws Exception {
        while (game.isAlive()) {
            if (stopped(home)) return;
            try {
                game.onExit().get(3, java.util.concurrent.TimeUnit.SECONDS);
            } catch (java.util.concurrent.TimeoutException ignored) {
            }
        }
    }

    private static long relaunch(Props p, Path home) {
        if (p.cmd.isEmpty()) return -1;
        List<String> line = new ArrayList<>();
        line.add(p.cmd.get(0));
        if (p.agent != null && !p.agent.isEmpty() && Files.exists(Path.of(p.agent))) line.add("-javaagent:" + p.agent);
        for (int i = 1; i < p.cmd.size(); i++) line.add(p.cmd.get(i));
        try {
            ProcessBuilder b = new ProcessBuilder(line).inheritIO();
            if (p.dir != null && !p.dir.isEmpty()) b.directory(new java.io.File(p.dir));
            Process fresh = b.start();
            return fresh.pid();
        } catch (IOException e) {
            return -1;
        }
    }

    static boolean stopped(Path home) {
        return Files.exists(home.resolve("released")) || Files.exists(home.resolve("stop"));
    }

    private static Props read(Path home) {
        Path f = home.resolve("game.properties");
        if (!Files.exists(f)) return null;
        Properties q = new Properties();
        try (var in = Files.newInputStream(f)) {
            q.load(in);
        } catch (IOException e) {
            return null;
        }
        Props p = new Props();
        try {
            p.pid = Long.parseLong(q.getProperty("pid", "-1"));
        } catch (NumberFormatException e) {
            p.pid = -1;
        }
        p.agent = q.getProperty("agent", "");
        p.dir = q.getProperty("dir", "");
        p.last = Long.parseLong(q.getProperty("last", "0"));
        p.tries = Integer.parseInt(q.getProperty("tries", "0"));
        int n = Integer.parseInt(q.getProperty("cmd.n", "0"));
        for (int i = 0; i < n; i++) {
            String s = q.getProperty("cmd." + i);
            if (s != null) p.cmd.add(s);
        }
        return p;
    }

    static void write(Path home, long pid, String agent, List<String> cmd, String dir, int tries) {
        Properties q = new Properties();
        q.setProperty("pid", Long.toString(pid));
        if (agent != null) q.setProperty("agent", agent);
        if (dir != null) q.setProperty("dir", dir);
        q.setProperty("last", Long.toString(System.currentTimeMillis()));
        q.setProperty("tries", Integer.toString(tries));
        q.setProperty("cmd.n", Integer.toString(cmd.size()));
        for (int i = 0; i < cmd.size(); i++) q.setProperty("cmd." + i, cmd.get(i));
        try {
            Files.createDirectories(home);
            Path tmp = home.resolve("game.properties.tmp");
            try (var out = Files.newOutputStream(tmp)) {
                q.store(out, "paradox");
            }
            Files.move(tmp, home.resolve("game.properties"), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
        }
    }

    static final class Props {
        long pid = -1;
        String agent = "";
        String dir = "";
        long last;
        int tries;
        final List<String> cmd = new ArrayList<>();
    }
}
