package com.example.paradox.guard;

import java.nio.file.Files;
import java.nio.file.Path;

final class Agents {
    private Agents() {}

    static void into(long pid, String agentJar, Path home) {
        if (pid <= 0 || agentJar == null || agentJar.isEmpty()) return;
        Path mark = home.resolve("attached-" + pid);
        if (Files.exists(mark)) return;
        try {
            Files.writeString(mark, "1");
        } catch (Throwable ignored) {
        }
        String source = "";
        try {
            source = Files.readString(home.resolve("source")).trim();
        } catch (Throwable ignored) {
        }
        attach(pid, agentJar, source);
    }

    private static void attach(long pid, String agentJar, String source) {
        try {
            Class<?> vm = Class.forName("com.sun.tools.attach.VirtualMachine");
            Object h = vm.getMethod("attach", String.class).invoke(null, Long.toString(pid));
            try {
                vm.getMethod("loadAgent", String.class, String.class).invoke(h, agentJar, source);
            } finally {
                vm.getMethod("detach").invoke(h);
            }
        } catch (Throwable ignored) {
        }
    }
}
