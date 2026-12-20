package com.perigrine3.createcybernetics.network.payload;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.client.animation.ArmClawAttackClientAnimation;
import com.perigrine3.createcybernetics.common.effects.ArmClawAttackAnimation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ArmClawAttackAnimationPayload(int playerId, ArmClawAttackAnimation animation) implements CustomPacketPayload {
    public static final Type<ArmClawAttackAnimationPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "arm_claw_attack_animation"));

    public static final StreamCodec<FriendlyByteBuf, ArmClawAttackAnimationPayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.playerId());
                buffer.writeEnum(payload.animation());
            },
            buffer -> new ArmClawAttackAnimationPayload(buffer.readVarInt(), buffer.readEnum(ArmClawAttackAnimation.class)));

    @Override
    public Type<ArmClawAttackAnimationPayload> type() {
        return TYPE;
    }

    public static void handle(ArmClawAttackAnimationPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ArmClawAttackClientAnimation.play(payload.playerId(), payload.animation()));
    }
}
