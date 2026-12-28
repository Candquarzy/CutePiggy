package net.cutepiggy.configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

final class Settings {
    private static final Properties VALUES = new Properties();

    static {
        var path = FabricLoader.getInstance().getConfigDir().resolve("cute_piggy.properties");
        if (Files.exists(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                VALUES.load(reader);
            } catch (IOException | IllegalArgumentException e) {
                System.getLogger("cute_piggy").log(System.Logger.Level.WARNING, "Invalid configuration", e);
            }
        }
    }

    static boolean enabled(String key) {
        return !"false".equalsIgnoreCase(VALUES.getProperty("animation." + key));
    }

    static double number(String key, double fallback, double min, double max) {
        try {
            double n = Double.parseDouble(VALUES.getProperty(key, ""));
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException ignored) {}
        return fallback;
    }

    static PiggySize.Odds weights(String key, PiggySize.Odds fallback) {
        String[] parts = VALUES.getProperty("weights." + key, "").split(",");
        if (parts.length == 3) {
            try {
                return new PiggySize.Odds(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()),
                        Integer.parseInt(parts[2].trim()));
            } catch (IllegalArgumentException ignored) {}
        }
        return fallback;
    }
}
