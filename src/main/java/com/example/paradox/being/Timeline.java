package com.example.paradox.being;

public final class Timeline {
    public static final int COVERED = 22;
    public static final int GROUND = 64;
    public static final int GROUND_END = 154;
    public static final int RIFT = 154;
    public static final int TORN = 157;
    public static final int DESCENT = 185;
    public static final int LAND = 295;
    public static final int FLOAT = 318;
    public static final int WHITE = 345;
    public static final int WORLD = 357;
    public static final int FREE = 365;
    public static final int CLEAR = 377;

    public static final double DROP = 10.5;

    private Timeline() {}

    public static double height(double age) {
        if (age < DESCENT) return DROP;
        if (age < LAND) {
            double s = (age - DESCENT) / (LAND - DESCENT);
            return DROP * Math.pow(1 - s, 1.35);
        }
        if (age < FLOAT) return 0;
        double up = smooth((age - FLOAT) / 45.0);
        return up * (0.75 + 0.16 * Math.sin((age - FLOAT) * 0.055));
    }

    public static double smooth(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }
}
