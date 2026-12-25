package com.example.paradox.nihil;

import java.security.Permission;

public final class Gate extends SecurityManager {
    private Gate() {}

    @Keep private static Gate OURS;

    public static void guard(boolean active) {
        if (!Origin.calledByUs()) return;
        try {
            Object now = System.getSecurityManager();
            if (!active) {
                if (now instanceof Gate) Raw.security(null);
                return;
            }
            if (OURS == null) OURS = new Gate();
            if (now == OURS) return;
            if (now != null && Origin.foreign(now.getClass())) Unbind.blame(now.getClass());
            Raw.security(OURS);
        } catch (Throwable ignored) {
        }
    }

    @Override public void checkExit(int status) {
        if (foreign()) throw new SecurityException("Paradox does not permit this");
    }

    @Override public void checkPermission(Permission p) {}

    @Override public void checkPermission(Permission p, Object context) {}

    private static boolean foreign() {
        try {
            if (!com.example.paradox.being.Axiom.active()) return false;
            return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                    .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass).anyMatch(Origin::foreign));
        } catch (Throwable t) {
            return false;
        }
    }
}
