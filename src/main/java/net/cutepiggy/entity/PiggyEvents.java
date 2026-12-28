package net.cutepiggy.entity;

import net.cutepiggy.init.ModEntities;
import net.cutepiggy.init.ModItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.object.builder.v1.trade.TradeOfferHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.scores.PlayerTeam;

public final class PiggyEvents {
    public static void register() {
        TradeOfferHelper.registerWanderingTraderOffers(2, offers -> offers.add((trader, random) -> new MerchantOffer(
                new ItemStack(Items.EMERALD, 15), new ItemStack(ModItems.PIGGY_SEAL), 1, 1, 0F)));
        UseEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (player.isSpectator() || !player.isAlive() || !(target instanceof Pig pig)
                    || pig.getType() != EntityType.PIG || !pig.isAlive()) return InteractionResult.PASS;
            // A saddled pig would otherwise mount the player before the offhand is tried.
            var seal = hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()
                    ? player.getOffhandItem() : player.getItemInHand(hand);
            if (!seal.is(ModItems.PIGGY_SEAL)) return InteractionResult.PASS;
            if (player.getCooldowns().isOnCooldown(seal.getItem())) return InteractionResult.FAIL;
            if (world instanceof ServerLevel level) {
                var type = ModEntities.CUTE_PIGGY;
                var converted = type.create(level);
                if (converted == null) return InteractionResult.FAIL;
                converted.initFromPig(pig);
                // A cancelled spawn must leave the original pig and all its equipment intact.
                if (!level.addFreshEntity(converted)) return InteractionResult.FAIL;
                if (pig.getLeashHolder() != null) {
                    converted.setLeashedTo(pig.getLeashHolder(), true);
                    pig.dropLeash(true, false);
                }
                if (pig.getTeam() instanceof PlayerTeam team) {
                    level.getScoreboard().addPlayerToTeam(converted.getScoreboardName(), team);
                }
                if (pig.isPassenger()) {
                    var vehicle = pig.getVehicle();
                    pig.stopRiding();
                    converted.startRiding(vehicle, true);
                }
                for (var rider : pig.getPassengers()) rider.startRiding(converted, true);
                pig.discard();
                player.getCooldowns().addCooldown(seal.getItem(), 200);
                converted.gameEvent(GameEvent.ENTITY_INTERACT, player);
                converted.playSound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 0.8F, 1.15F);
                level.sendParticles(ParticleTypes.WAX_ON, converted.getX(), converted.getY(0.6), converted.getZ(),
                        10, converted.getBbWidth() * 0.4, converted.getBbHeight() * 0.35, converted.getBbWidth() * 0.4, 0.02);
            }
            return InteractionResult.SUCCESS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            var stick = player.getItemInHand(hand);
            if (player.isSpectator() || !stick.is(Items.CARROT_ON_A_STICK)
                    || !(player.getControlledVehicle() instanceof CutePiggyEntity pig)) return InteractionResultHolder.pass(stick);
            if (!world.isClientSide() && pig.boost()) {
                stick.hurtAndBreak(7, player, rider -> rider.broadcastBreakEvent(hand));
                if (stick.isEmpty()) {
                    var rod = new ItemStack(Items.FISHING_ROD);
                    rod.setTag(stick.getTag());
                    player.setItemInHand(hand, rod);
                }
            }
            return InteractionResultHolder.success(player.getItemInHand(hand));
        });
    }
}
