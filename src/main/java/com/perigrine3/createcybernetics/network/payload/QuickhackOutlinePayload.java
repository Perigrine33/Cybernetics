package com.perigrine3.createcybernetics.network.payload;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.client.QuickhackClientOutline;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record QuickhackOutlinePayload(int castId, int entityId) implements CustomPacketPayload {
    public static final Type<QuickhackOutlinePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "quickhack_outline"));
    public static final StreamCodec<FriendlyByteBuf, QuickhackOutlinePayload> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.castId());
                buffer.writeVarInt(payload.entityId());
            },
            buffer -> new QuickhackOutlinePayload(buffer.readVarInt(), buffer.readVarInt()));

    @Override
    public Type<QuickhackOutlinePayload> type() {
        return TYPE;
    }

    public static void handle(QuickhackOutlinePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> QuickhackClientOutline.updateCast(payload.castId(), payload.entityId()));
    }
}
