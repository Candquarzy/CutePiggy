package net.cutepiggy.configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import net.cutepiggy.configuration.PiggySize.Tier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.storage.LevelResource;

/** Client options apply immediately. Server options are snapshotted when a world opens. */
public final class Settings {
    public static final List<String> ANIMATIONS = List.of("sniff", "shake", "happy", "sleep",
            "dig", "sit", "wallow", "pet", "hearts");
    public record Range(Number initial, double min, double max) {}
    public static final Map<String, Range> NUMBERS = new LinkedHashMap<>();
    public static final Map<String, String> WEIGHTS = new LinkedHashMap<>();
    private static final Path GLOBAL = FabricLoader.getInstance().getConfigDir().resolve("cute_piggy.properties");
    private static final System.Logger LOG = System.getLogger("cute_piggy");
    private static volatile Properties global;
    private static volatile Properties active;
    private static Path world;
    private static Properties pending;

    static {
        NUMBERS.put("trust.feedCooldownSeconds", new Range(3, 1, 3600));
        WEIGHTS.put("weights.spawn", format(PiggySize.SPAWN));
        for (var tier : Tier.values()) {
            String prefix = tier.name().toLowerCase(Locale.ROOT) + ".";
            NUMBERS.put(prefix + "healthBonus", new Range(tier.bonusHealth, 0, 1014));
            NUMBERS.put(prefix + "speedFactor", new Range(tier.speedFactor, .1, 4));
            NUMBERS.put(prefix + "extraPork", new Range(tier.extraPork, 0, 63));
            NUMBERS.put(prefix + "cooldownTicks", new Range(tier.breedingCooldownTicks(6000), 1, 1728000));
            for (var b : Tier.values()) {
                if (tier.ordinal() <= b.ordinal()) WEIGHTS.put("weights." + (tier + "_" + b).toLowerCase(Locale.ROOT),
                        format(PiggySize.offspring(tier, b)));
            }
        }
    }

    private static String format(PiggySize.Odds odds) {
        return odds.normal() + "," + odds.large() + "," + odds.giant();
    }

    public static void register() {
        Properties defaults = new Properties();
        defaults.setProperty("interaction.allowOccupiedOffhand", "true");
        ANIMATIONS.forEach(key -> defaults.setProperty("animation." + key, "true"));
        NUMBERS.forEach((key, range) -> defaults.setProperty(key, range.initial().toString()));
        WEIGHTS.forEach(defaults::setProperty);
        global = load(GLOBAL, defaults);
        active = global;
        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                open(server.getWorldPath(LevelResource.ROOT).resolve("serverconfig/cute_piggy.properties")));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> close());
    }

    private static synchronized void open(Path file) {
        Properties defaults = new Properties();
        NUMBERS.keySet().forEach(key -> defaults.put(key, global.get(key)));
        WEIGHTS.keySet().forEach(key -> defaults.put(key, global.get(key)));
        world = file;
        pending = load(file, defaults);
        active = pending;
    }

    private static synchronized void close() {
        world = null;
        pending = null;
        active = global;
    }

    private static Properties load(Path file, Properties defaults) {
        if (!Files.exists(file)) {
            write(file, defaults);
            return defaults;
        }
        Properties data = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            data.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot read " + file, e);
            return defaults;
        }
        defaults.forEach((k, v) -> {
            String key = k.toString();
            String value = data.getProperty(key, v.toString()).trim();
            if (!valid(key, value)) {
                LOG.log(System.Logger.Level.WARNING, "Invalid " + key + " in " + file);
                value = v.toString();
            }
            data.setProperty(key, value);
        });
        return data;
    }

    private static boolean write(Path file, Properties values) {
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), "cute_piggy", ".tmp");
            try {
                try (var writer = Files.newBufferedWriter(temp)) {
                    values.store(writer, "Cute Piggy | weights: normal,large,giant");
                }
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                return true;
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            LOG.log(System.Logger.Level.ERROR, "Cannot save " + file, e);
            return false;
        }
    }

    public static boolean valid(String key, String value) {
        try {
            if (WEIGHTS.containsKey(key)) {
                String[] parts = value.split(",", -1);
                if (parts.length != 3) return false;
                for (String part : parts) {
                    int n = Integer.parseInt(part.trim());
                    if (n < 0 || n > 1_000_000) return false;
                }
                return true;
            }
            Range range = NUMBERS.get(key);
            if (range == null) return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
            double n = range.initial() instanceof Integer ? Integer.parseInt(value) : Double.parseDouble(value);
            return n >= range.min() && n <= range.max();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public record Edit(Path file, Properties values) {
        public void save() { Settings.save(this); }
    }

    public static synchronized Edit edit() {
        Properties copy = (Properties) global.clone();
        if (world != null) {
            NUMBERS.keySet().forEach(key -> copy.put(key, pending.get(key)));
            WEIGHTS.keySet().forEach(key -> copy.put(key, pending.get(key)));
        }
        return new Edit(world, copy);
    }

    private static synchronized void save(Edit edit) {
        if (!java.util.Objects.equals(edit.file(), world)) return;
        Properties client = (Properties) global.clone();
        Properties balance = world == null ? client : (Properties) pending.clone();
        edit.values().forEach((k, v) -> {
            String key = k.toString();
            if (valid(key, v.toString())) {
                if (NUMBERS.containsKey(key) || WEIGHTS.containsKey(key)) balance.put(k, v);
                else if (key.startsWith("animation.") || key.equals("interaction.allowOccupiedOffhand")) client.put(k, v);
            }
        });
        if (!client.equals(global) && write(GLOBAL, client)) global = client;
        if (world == null) active = global;
        else if (!balance.equals(pending) && write(world, balance)) pending = balance;
    }

    public static boolean allowOccupiedOffhand() {
        return Boolean.parseBoolean(global.getProperty("interaction.allowOccupiedOffhand", "true"));
    }

    public static boolean enabled(String key) {
        return Boolean.parseBoolean(global.getProperty("animation." + key, "true"));
    }

    static double number(String key) { return Double.parseDouble(active.getProperty(key)); }

    static PiggySize.Odds weights(String key, PiggySize.Odds fallback) {
        String[] parts = active.getProperty("weights." + key).split(",");
        int a = Integer.parseInt(parts[0].trim());
        int b = Integer.parseInt(parts[1].trim());
        int c = Integer.parseInt(parts[2].trim());
        return a + b + c == 0 ? fallback : new PiggySize.Odds(a, b, c);
    }
}
