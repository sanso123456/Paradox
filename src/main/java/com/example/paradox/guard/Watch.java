package com.example.paradox.guard;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;

public final class Watch {
    private Watch() {}

    private static volatile boolean on;
    private static volatile Process guard;
    private static Path home;
    private static String agentJar = "";
    private static String sourceJar = "";
    private static long last;

    private static boolean idle() {
        return System.getProperty("forge.enabledGameTestNamespaces") != null || Boolean.getBoolean("paradox.noguard") || !com.example.paradox.Settings.guardProcess;
    }

    public static synchronized void arm() {
        if (idle()) return;
        try {
            if (home == null && !prepare()) return;
            Files.deleteIfExists(home.resolve("released"));
            long self = ProcessHandle.current().pid();
            Guardian.write(home, self, agentJar, line(), System.getProperty("user.dir", "."), 0);
            if (guard == null || !guard.isAlive()) {
                if (System.currentTimeMillis() - last > 3000L) {
                    last = System.currentTimeMillis();
                    spawn();
                }
            }
            on = true;
        } catch (Throwable ignored) {
        }
    }

    public static synchronized void release() {
        if (home == null) return;
        try {
            Files.writeString(home.resolve("released"), "1");
        } catch (Throwable ignored) {
        }
        on = false;
    }

    private static boolean prepare() {
        try {
            Path src = Path.of(Watch.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            if (!Files.isRegularFile(src)) return false;
            sourceJar = src.toString();
            home = Path.of(System.getProperty("user.dir", "."), "paradox-guard");
            Files.createDirectories(home);
            Files.writeString(home.resolve("source"), sourceJar);
            agentJar = build(src);
            return agentJar != null;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String build(Path src) {
        try {
            Path out = home.resolve("agent.jar");
            Manifest mf = new Manifest();
            Attributes a = mf.getMainAttributes();
            a.put(Attributes.Name.MANIFEST_VERSION, "1.0");
            a.putValue("Premain-Class", "com.example.paradox.guard.Agent");
            a.putValue("Agent-Class", "com.example.paradox.guard.Agent");
            a.putValue("Can-Retransform-Classes", "true");
            a.putValue("Can-Redefine-Classes", "true");
            try (JarFile jar = new JarFile(src.toFile()); JarOutputStream o = new JarOutputStream(Files.newOutputStream(out), mf)) {
                var it = jar.entries();
                while (it.hasMoreElements()) {
                    var e = it.nextElement();
                    String n = e.getName();
                    if (!n.startsWith("com/example/paradox/guard/Agent") || !n.endsWith(".class")) continue;
                    o.putNextEntry(new ZipEntry(n));
                    try (var in = jar.getInputStream(e)) {
                        in.transferTo(o);
                    }
                    o.closeEntry();
                }
            }
            return out.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static List<String> line() {
        List<String> cmd = new ArrayList<>();
        try {
            ProcessHandle.Info in = ProcessHandle.current().info();
            String bin = in.command().orElse(System.getProperty("java.home") + "/bin/java");
            cmd.add(bin);
            if (in.arguments().isPresent()) {
                for (String s : in.arguments().get()) cmd.add(s);
            }
        } catch (Throwable ignored) {
        }
        return cmd;
    }

    private static void spawn() {
        try {
            String bin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
            List<String> cmd = new ArrayList<>();
            cmd.add(bin);
            cmd.add("-cp");
            cmd.add(sourceJar);
            cmd.add("com.example.paradox.guard.Guardian");
            cmd.add(home.toString());
            ProcessBuilder b = new ProcessBuilder(cmd);
            b.redirectErrorStream(true);
            b.redirectOutput(home.resolve("guardian.log").toFile());
            guard = b.start();
        } catch (Throwable ignored) {
        }
    }
}
