package com.example.paradox.nihil;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Origin {
    private static final String[] PLATFORM = {
            "java.", "javax.", "jdk.", "sun.", "com.sun.", "net.minecraft.", "net.minecraftforge.", "com.mojang.", "cpw.mods.",
            "org.objectweb.", "org.apache.", "org.slf4j.", "org.lwjgl.", "org.joml.", "org.spongepowered.", "org.openjdk.", "org.jline.",
            "org.antlr.", "org.codehaus.", "it.unimi.", "io.netty.", "com.google.", "kotlin.", "kotlinx.", "oshi.", "software.", "com.ibm.",
            "com.electronwill.", "joptsimple.", "com.example.paradox."};
    @Keep private static Map<Class<?>, Integer> KNOWN = new ConcurrentHashMap<>();
    private static final int OURS = 0, VANILLA = 1, BELOW = 2, OTHER = 3;

    private Origin() {}

    private static int of(Class<?> c) {
        Integer k = KNOWN.get(c);
        if (k == null) KNOWN.put(c, k = judge(c));
        return k;
    }

    private static int judge(Class<?> c) {
        while (c.isArray()) c = c.getComponentType();
        if (c.isPrimitive()) return BELOW;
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
        if (m.isNamed()) return m.getName();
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
