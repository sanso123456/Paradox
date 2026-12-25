package com.example.paradox.nihil;

import java.util.concurrent.LinkedBlockingQueue;

public final class Voice {
    @Keep private static LinkedBlockingQueue<String> WORDS = new LinkedBlockingQueue<>(256);
    private static volatile Thread mouth;
    private static volatile long began;

    private Voice() {}

    public static void say(String s) {
        try {
            LinkedBlockingQueue<String> words = WORDS;
            if (words == null) return;
            words.offer(s);
            Thread t = mouth;
            if (t != null && t.isAlive() && (began == 0 || Math.abs(System.nanoTime() - began) < 5_000_000_000L)) return;
            Thread n = new Thread(() -> {
                while (mouth == Thread.currentThread()) {
                    try {
                        String w = words.take();
                        began = System.nanoTime();
                        System.out.println(w);
                        began = 0;
                    } catch (Throwable ignored) {
                    }
                }
            }, "paradox-voice");
            n.setDaemon(true);
            began = 0;
            mouth = n;
            n.start();
        } catch (Throwable ignored) {
        }
    }

    public static void say(String s, Throwable t) {
        java.io.StringWriter w = new java.io.StringWriter();
        w.write(s + System.lineSeparator());
        try {
            t.printStackTrace(new java.io.PrintWriter(w, true));
        } catch (Throwable ignored) {
        }
        say(w.toString());
    }
}
