package com.example.paradox.nihil;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Origin {
    private static final String[] PLATFORM = {
            "java.", "javax.", "jdk.", "sun.", "com.sun.", "net.minecraft.", "net.minecraftforge.", "com.mojang.", "cpw.mods.",
            "org.objectweb.", "org.apache.", "org.slf4j.", "org.lwjgl.", "org.joml.", "org.spongepowered.", "org.openjdk.", "org.jline.",
            "org.antlr.", "org.codehaus.", "it.unimi.", "io.netty.", "com.google.", "kotlin.", "kotlinx.", "oshi.", "software.", "com.ibm.",
            "com.electronwill.", "joptsimple.", "com.example.paradox."};
    private static final ClassValue<Boolean> PLANTED = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> c) {
            if (c.isHidden() || !net.minecraft.world.entity.Entity.class.isAssignableFrom(c)) return false;
            Class<?> top = net.minecraft.world.entity.Entity.class;
            if (c.getModule() != top.getModule() || c.getClassLoader() != top.getClassLoader()) return c.getName().startsWith("net.minecraft.") || c.getName().startsWith("net.minecraftforge.") && c.getClassLoader() != net.minecraftforge.common.MinecraftForge.class.getClassLoader();
            return c.getClassLoader().getResource(c.getName().replace('.', '/') + ".class") == null
                    && c.getResource("/" + c.getName().replace('.', '/') + ".class") == null;
        }
    };
    private static final int OURS = 0, VANILLA = 1, BELOW = 2, OTHER = 3;

    private Origin() {}

    private static int of(Class<?> c) {
        while (c.isArray()) c = c.getComponentType();
        if (c.isPrimitive()) return BELOW;
        if (PLANTED.get(c)) return OTHER;
        Module m = c.getModule();
        if (m == Origin.class.getModule() && m.isNamed()) return OURS;
        if (m.isNamed()) {
            if (c.getClassLoader() != Origin.class.getClassLoader()) return BELOW;
            return m.getName().equals("minecraft") ? VANILLA : m.getName().equals("forge") ? BELOW : OTHER;
        }
        String n = c.getName();
        if (n.startsWith("com.example.paradox.")) return OURS;
        if (n.startsWith("net.minecraft.")) return VANILLA;
        for (String p : PLATFORM) if (n.startsWith(p)) return BELOW;
        return OTHER;
    }

    public static boolean vanilla(Class<?> c) { return of(c) == VANILLA; }

    public static boolean foreign(Class<?> c) { return of(c) == OTHER; }

    public static String family(Class<?> c) {
        Module m = c.getModule();
        if (m.isNamed()) return PLANTED.get(c) ? m.getName() + "/" + c.getName() : m.getName();
        ClassLoader by = c.getClassLoader();
        if (by != null && by != Origin.class.getClassLoader() && by.getClass() != c && foreign(by.getClass())) return family(by.getClass());
        String n = c.getName();
        int at = 0, parts = 0;
        for (int i = n.indexOf('.'); i >= 0 && parts < 3; i = n.indexOf('.', i + 1), parts++) at = i;
        return n.substring(0, at);
    }

    public static boolean calledBy(Class<?> c) {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).skip(2).filter(k -> !k.getName().startsWith("java.lang.reflect.")
                        && !k.getName().startsWith("jdk.internal.reflect.") && !k.getName().startsWith("java.lang.invoke.")).findFirst().orElse(null)) == c;
    }

    public static boolean calledByUs() {
        Class<?> who = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).skip(2).filter(k -> !k.getName().startsWith("java.lang.reflect.")
                        && !k.getName().startsWith("jdk.internal.reflect.") && !k.getName().startsWith("java.lang.invoke.")).findFirst().orElse(null));
        return who != null && who.getName().startsWith("com.example.paradox.") && who.getModule() == Origin.class.getModule();
    }

    public static boolean foreignCall() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).anyMatch(Origin::foreign));
    }
}
