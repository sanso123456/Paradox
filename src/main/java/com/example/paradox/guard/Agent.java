package com.example.paradox.guard;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.jar.JarFile;

public final class Agent {
    private Agent() {}

    private static final Map<String, byte[]> PRISTINE = new ConcurrentHashMap<>();
    private static volatile Instrumentation inst;
    private static volatile String source;

    public static void premain(String args, Instrumentation i) {
        start(args, i);
    }

    public static void agentmain(String args, Instrumentation i) {
        start(args, i);
    }

    private static synchronized void start(String args, Instrumentation i) {
        if (inst != null) return;
        inst = i;
        source = args;
        i.addTransformer(new Keeper(), true);
        reassert();
        Thread t = new Thread(Agent::loop, "paradox-keeper");
        t.setDaemon(true);
        t.start();
    }

    private static boolean ours(String name) {
        return name != null && name.startsWith("com/example/paradox/") && !name.startsWith("com/example/paradox/mixin/") && !name.startsWith("com/example/paradox/guard/");
    }

    private static byte[] pristine(String name) {
        byte[] b = PRISTINE.get(name);
        if (b != null) return b.length == 0 ? null : b;
        b = read(name);
        PRISTINE.put(name, b == null ? new byte[0] : b);
        return b;
    }

    private static byte[] read(String name) {
        if (source == null || source.isEmpty()) return null;
        try (JarFile jar = new JarFile(source)) {
            var e = jar.getEntry(name + ".class");
            if (e == null) return null;
            try (var in = jar.getInputStream(e)) {
                return in.readAllBytes();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    private static final class Keeper implements ClassFileTransformer {
        @Override public byte[] transform(ClassLoader loader, String name, Class<?> being, ProtectionDomain domain, byte[] buffer) {
            if (!ours(name)) return null;
            byte[] good = pristine(name);
            if (good == null) return null;
            if (buffer != null && java.util.Arrays.equals(good, buffer)) return null;
            return good.clone();
        }
    }

    private static void reassert() {
        Instrumentation i = inst;
        if (i == null) return;
        try {
            List<java.lang.instrument.ClassDefinition> fix = new ArrayList<>();
            for (Class<?> c : i.getAllLoadedClasses()) {
                String n = c.getName().replace('.', '/');
                if (!ours(n) || !i.isModifiableClass(c)) continue;
                byte[] good = pristine(n);
                if (good != null) fix.add(new java.lang.instrument.ClassDefinition(c, good));
            }
            if (!fix.isEmpty()) i.redefineClasses(fix.toArray(new java.lang.instrument.ClassDefinition[0]));
        } catch (Throwable ignored) {
        }
    }

    private static void loop() {
        while (true) {
            try {
                Thread.sleep(1000L);
                reassert();
            } catch (Throwable ignored) {
            }
        }
    }
}
