package com.example.paradox;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class Settings {
    public static int sight = 64;
    public static boolean erasePlayers = true;
    public static boolean erasePlain = true;
    public static boolean softFlash = false;
    public static boolean guardOutside = true;
    public static boolean guardProcess = true;

    private static final String DEFAULT = """
            sight=64
            erasePlayers=true
            erasePlain=true
            softFlash=false
            guardOutside=true
            guardProcess=true
            """;

    private static boolean loaded;

    private Settings() {}

    public static int[] now() { return new int[]{sight, erasePlayers ? 1 : 0, erasePlain ? 1 : 0, softFlash ? 1 : 0, guardOutside ? 1 : 0}; }

    public static void keep() {
        int[] v = com.example.paradox.nihil.Mend.settings(now());
        sight = v[0];
        erasePlayers = v[1] == 1;
        erasePlain = v[2] == 1;
        softFlash = v[3] == 1;
        guardOutside = v[4] == 1;
    }

    public static void load() {
        if (loaded || !com.example.paradox.nihil.Origin.calledByUs()) return;
        loaded = true;
        try {
            Path p = FMLPaths.CONFIGDIR.get().resolve("paradox.properties");
            if (!Files.exists(p)) Files.writeString(p, DEFAULT, StandardCharsets.UTF_8);
            Properties v = new Properties();
            try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
                v.load(r);
            }
            sight = Math.max(8, Math.min(128, Integer.parseInt(v.getProperty("sight", "64").trim())));
            erasePlayers = Boolean.parseBoolean(v.getProperty("erasePlayers", "true").trim());
            erasePlain = Boolean.parseBoolean(v.getProperty("erasePlain", "true").trim());
            softFlash = Boolean.parseBoolean(v.getProperty("softFlash", "false").trim());
            guardOutside = Boolean.parseBoolean(v.getProperty("guardOutside", "true").trim());
            guardProcess = Boolean.parseBoolean(v.getProperty("guardProcess", "true").trim());
        } catch (Exception e) {
            System.err.println("[Paradox] config/paradox.properties could not be read, using defaults: " + e);
        }
        com.example.paradox.nihil.Mend.first(now());
    }
}
