package net.cutepiggy.configuration;

import java.util.Locale;
import net.cutepiggy.configuration.PiggySize.Odds;
import net.cutepiggy.configuration.PiggySize.Tier;

public final class BalanceSettings {
    public record Stats(int healthBonus, double speedFactor, int extraPork, int cooldownTicks) {}

    public static Stats stats(float size) {
        var tier = PiggySize.tier(size);
        String prefix = tier.name().toLowerCase(Locale.ROOT) + ".";
        return new Stats((int) Settings.number(prefix + "healthBonus"),
                Settings.number(prefix + "speedFactor"),
                (int) Settings.number(prefix + "extraPork"),
                (int) Settings.number(prefix + "cooldownTicks"));
    }

    public static long feedCooldownTicks() {
        return (long) Settings.number("trust.feedCooldownSeconds") * 20L;
    }

    public static Odds spawn() { return Settings.weights("spawn", PiggySize.SPAWN); }

    public static Odds offspring(Tier a, Tier b) {
        if (a.ordinal() > b.ordinal()) return offspring(b, a);
        return Settings.weights((a.name() + "_" + b.name()).toLowerCase(Locale.ROOT), PiggySize.offspring(a, b));
    }
}
