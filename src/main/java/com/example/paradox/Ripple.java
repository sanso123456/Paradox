package com.example.paradox;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

public final class Ripple {
    private Ripple() {}

    public static Component text(String s) {
        double t = System.currentTimeMillis() % 1_000_000L / 1000.0;
        MutableComponent out = Component.empty();
        for (int i = 0; i < s.length(); i++) out.append(Component.literal(s.substring(i, i + 1)).withStyle(Style.EMPTY.withColor(TextColor.fromRgb(shade(i, t)))));
        return out;
    }

    public static int shade(int letter, double seconds) {
        double w = 0.5 + 0.5 * Math.sin(2 * Math.PI * (seconds * 0.55 - letter * 0.14));
        double v = Math.max(0, Math.min(1, (w - 0.5) * 1.25 + 0.5));
        int g = (int) Math.round(255 * v);
        return g << 16 | g << 8 | g;
    }
}
