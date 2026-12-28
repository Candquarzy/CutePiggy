package net.cutepiggy.network;

import net.cutepiggy.CutePiggyMod;
import net.cutepiggy.entity.CutePiggyEntity;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class TrustFill {
    public static final ResourceLocation TYPE = CutePiggyMod.id("trust_fill");

    public static void send(ServerPlayer player, CutePiggyEntity pig, int score) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(pig.getId());
        buf.writeVarInt(score);
        ServerPlayNetworking.send(player, TYPE, buf);
    }
}
