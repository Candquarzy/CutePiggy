package net.cutepiggy.entity;

import net.cutepiggy.init.ModEntities;
import net.cutepiggy.init.ModItems;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ConversionParams;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;

public final class PiggyEvents {
    public static void register() {
        UseEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (player.isSpectator() || !player.isAlive() || !(target instanceof Pig pig)
                    || pig.getType() != EntityTypes.PIG || !pig.isAlive()) return InteractionResult.PASS;
            // A saddled pig would otherwise mount the player before the offhand is tried.
            var seal = hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()
                    ? player.getOffhandItem() : player.getItemInHand(hand);
            if (!seal.is(ModItems.PIGGY_SEAL)) return InteractionResult.PASS;
            if (player.getCooldowns().isOnCooldown(seal)) return InteractionResult.FAIL;
            if (world instanceof ServerLevel level) {
                var converted = pig.convertTo(ModEntities.CUTE_PIGGY, ConversionParams.single(pig, true, true),
                        next -> next.initFromPig(pig));
                if (converted == null) return InteractionResult.FAIL;
                var cooldown = seal.get(DataComponents.USE_COOLDOWN);
                if (cooldown != null) cooldown.apply(seal, player);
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
                    || !(player.getControlledVehicle() instanceof CutePiggyEntity pig)) return InteractionResult.PASS;
            if (!world.isClientSide() && pig.boost()) {
                var result = stick.hurtAndConvertOnBreak(7, Items.FISHING_ROD, player, hand.asEquipmentSlot());
                if (result != stick) player.setItemInHand(hand, result);
            }
            return InteractionResult.SUCCESS;
        });
    }
}
