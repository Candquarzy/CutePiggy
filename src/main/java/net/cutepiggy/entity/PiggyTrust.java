package net.cutepiggy.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.cutepiggy.configuration.BalanceSettings;
import net.cutepiggy.network.TrustFill;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Server-owned taming progress for one pig. The first completed bond ends the process. */
final class PiggyTrust {
    private static final int MAX = 100;
    private static final int PET_GAIN = 2;
    private static final int ATTACK_LOSS = 50;
    private record Bond(int score, long readyAt) {}
    private static final Bond EMPTY = new Bond(0, 0);
    private final Map<UUID, Bond> bonds = new HashMap<>();
    private final CutePiggyEntity pig;

    PiggyTrust(CutePiggyEntity pig) { this.pig = pig; }

    static int foodGain(ItemStack food) {
        if (food.is(Items.GOLDEN_APPLE)) return 50;
        if (food.is(Items.GOLDEN_CARROT)) return 20;
        if (food.is(Items.CARROT)) return 10;
        return 8;
    }

    int score(UUID id) {
        return id.equals(pig.tamerId()) ? MAX : bonds.getOrDefault(id, EMPTY).score();
    }

    boolean ready(UUID id, long now) {
        return !pig.isTamed() && now >= bonds.getOrDefault(id, EMPTY).readyAt();
    }

    void fed(Player player, int gain, boolean heartsShown) {
        long now = pig.level().getGameTime();
        if (!ready(player.getUUID(), now)) return;
        add(player, gain, now + BalanceSettings.feedCooldownTicks(), heartsShown);
    }

    void petted(Player player) {
        if (pig.isTamed()) return;
        // Petting leaves the feeding deadline unchanged.
        long readyAt = bonds.getOrDefault(player.getUUID(), EMPTY).readyAt();
        add(player, PET_GAIN, readyAt, false);
    }

    private void add(Player player, int gain, long readyAt, boolean heartsShown) {
        UUID id = player.getUUID();
        int next = score(id) + gain;
        if (next >= MAX) {
            pig.setTamer(id);
            bonds.clear();
            if (player instanceof ServerPlayer serverPlayer) CriteriaTriggers.TAME_ANIMAL.trigger(serverPlayer, pig);
        } else {
            bonds.put(id, new Bond(next, readyAt));
            if (player instanceof ServerPlayer viewer) TrustFill.send(viewer, pig, next);
        }
        // A breeding feed already emitted hearts. Give every other gain exactly one burst.
        if (!heartsShown) {
            pig.level().broadcastEntityEvent(pig, next >= MAX
                    ? EntityEvent.IN_LOVE_HEARTS : CutePiggyEntity.INTERACTION_HEARTS);
        }
    }

    void hurt(DamageSource source) {
        if (pig.isTamed() || !(source.getEntity() instanceof Player player)) return;
        if (!source.is(DamageTypes.PLAYER_ATTACK) && !source.is(DamageTypes.MACE_SMASH)
                && !source.is(DamageTypes.SPEAR) && !source.is(DamageTypeTags.IS_PROJECTILE)
                && !source.is(DamageTypes.FIREWORKS)) return;
        UUID id = player.getUUID();
        Bond bond = bonds.getOrDefault(id, EMPTY);
        if (bond.score() == 0) return;
        // A hit cannot reset a feeding cooldown, even when the score drops to zero.
        int reduced = Math.max(0, bond.score() - ATTACK_LOSS);
        bonds.put(id, new Bond(reduced, bond.readyAt()));
        if (player instanceof ServerPlayer viewer) TrustFill.send(viewer, pig, reduced);
    }

    void save(ValueOutput out, long now) {
        if (!pig.isTamed() && !bonds.isEmpty()) {
            var list = out.childrenList("CutePiggyTrust");
            bonds.forEach((id, bond) -> {
                if (bond.score() == 0 && bond.readyAt() <= now) return;
                var row = list.addChild();
                row.store("Player", UUIDUtil.CODEC, id);
                row.putInt("Trust", bond.score());
                row.putLong("ReadyAt", bond.readyAt());
            });
        }
    }

    void load(ValueInput in, long now) {
        bonds.clear();
        if (pig.isTamed()) return;
        for (var row : in.childrenListOrEmpty("CutePiggyTrust")) {
            UUID id = row.read("Player", UUIDUtil.CODEC).orElse(null);
            if (id == null) continue;
            int score = Math.clamp(row.getIntOr("Trust", 0), 0, MAX - 1);
            // A saved timer must not outlast the current feeding interval after an upgrade.
            long ready = Math.clamp(row.getLongOr("ReadyAt", 0), 0L, now + BalanceSettings.feedCooldownTicks());
            if (score > 0 || ready > now) bonds.put(id, new Bond(score, ready));
        }
    }
}
