package net.cutepiggy;

import net.cutepiggy.configuration.Settings;
import net.cutepiggy.entity.PiggyEvents;
import net.cutepiggy.init.ModEntities;
import net.cutepiggy.init.ModItems;
import net.cutepiggy.network.TrustFill;
import net.cutepiggy.world.PiggySpawns;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public final class CutePiggyMod implements ModInitializer {
    public static final String ID = "cute_piggy";

    @Override public void onInitialize() {
        Settings.register();
        ModEntities.register();
        ModItems.register();
        PiggySpawns.register();
        TrustFill.register();
        PiggyEvents.register();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }
}
