package net.cutepiggy.client;

import java.util.Optional;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.cutepiggy.configuration.Settings;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class PiggyConfigScreen {
    private static Component text(String key) {
        return Component.translatable("cute_piggy.configuration." + key);
    }

    static Screen create(Screen parent) {
        var edit = Settings.edit();
        var values = edit.values();
        var builder = ConfigBuilder.create().setParentScreen(parent).setTitle(text("title"))
                .setSavingRunnable(edit::save);
        var fields = builder.entryBuilder();
        var visuals = builder.getOrCreateCategory(text("section.cute.piggy.client.toml"));
        for (String id : Settings.ANIMATIONS) {
            String key = "animation." + id;
            visuals.addEntry(fields.startBooleanToggle(text(id), Boolean.parseBoolean(values.getProperty(key)))
                    .setDefaultValue(true).setTooltip(text(id + ".tooltip"))
                    .setSaveConsumer(v -> values.setProperty(key, v.toString())).build());
        }
        visuals.addEntry(fields.startBooleanToggle(text("allowOccupiedOffhand"), Settings.allowOccupiedOffhand())
                .setDefaultValue(true).setTooltip(text("allowOccupiedOffhand.tooltip"))
                .setSaveConsumer(v -> values.setProperty("interaction.allowOccupiedOffhand", v.toString())).build());
        var animals = builder.getOrCreateCategory(text("section.cute.piggy.server.toml"));
        var scope = text(edit.file() == null ? "defaults" : "world");
        animals.addEntry(fields.startTextDescription(scope).build());
        Settings.NUMBERS.forEach((key, range) -> {
            String[] path = key.split("\\.");
            var label = Component.translatable("cute_piggy.configuration." + path[0]).append(" · ").append(text(path[1]));
            var tooltip = text(path[1] + ".tooltip");
            if (range.initial() instanceof Integer) {
                animals.addEntry(fields.startIntField(label, Integer.parseInt(values.getProperty(key)))
                        .setDefaultValue(range.initial().intValue()).setMin((int) range.min()).setMax((int) range.max())
                        .setTooltip(tooltip).setSaveConsumer(v -> values.setProperty(key, v.toString())).build());
            } else {
                animals.addEntry(fields.startDoubleField(label, Double.parseDouble(values.getProperty(key)))
                        .setDefaultValue(range.initial().doubleValue()).setMin(range.min()).setMax(range.max())
                        .setTooltip(tooltip).setSaveConsumer(v -> values.setProperty(key, v.toString())).build());
            }
        });
        var weights = builder.getOrCreateCategory(text("weights"));
        weights.addEntry(fields.startTextDescription(scope).build());
        Settings.WEIGHTS.forEach((key, initial) -> {
            String id = key.substring("weights.".length());
            weights.addEntry(fields.startStrField(text(id), values.getProperty(key)).setDefaultValue(initial)
                    .setTooltip(text(id + ".tooltip"))
                    .setErrorSupplier(value -> Settings.valid(key, value) ? Optional.empty() : Optional.of(text("invalidWeights")))
                    .setSaveConsumer(value -> values.setProperty(key, value)).build());
        });
        return builder.build();
    }
}
