package net.cutepiggy.configuration;

import java.util.Locale;
import net.cutepiggy.configuration.PiggySize.Odds;
import net.cutepiggy.configuration.PiggySize.Tier;

public final class BalanceSettings {
    public record Stats(int healthBonus, double speedFactor, int extraPork, int cooldownTicks) {}

    public static Stats stats(float size) {
        var tier = PiggySize.tier(size);
        String prefix = tier.name().toLowerCase(Locale.ROOT) + ".";
        return new Stats((int) Settings.number(prefix + "healthBonus", tier.bonusHealth, 0, 1014),
                Settings.number(prefix + "speedFactor", tier.speedFactor, .1, 4),
                (int) Settings.number(prefix + "extraPork", tier.extraPork, 0, 63),
                (int) Settings.number(prefix + "cooldownTicks", tier.breedingCooldownTicks(6000), 1, 1728000));
    }

    public static long feedCooldownTicks() {
        return (long) Settings.number("trust.feedCooldownSeconds", 3, 1, 3600) * 20L;
    }

    public static Odds spawn() { return Settings.weights("spawn", PiggySize.SPAWN); }

    public static Odds offspring(Tier a, Tier b) {
        if (a.ordinal() > b.ordinal()) return offspring(b, a);
        return Settings.weights((a.name() + "_" + b.name()).toLowerCase(Locale.ROOT), PiggySize.offspring(a, b));
    }
}
