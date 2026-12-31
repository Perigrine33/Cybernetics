package com.perigrine3.createcybernetics.network.handler;

import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.network.payload.OpenCyberdeckPayload;
import com.perigrine3.createcybernetics.screen.custom.cyberdeck.CyberdeckMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class OpenCyberdeckPayloadHandler {
    private OpenCyberdeckPayloadHandler() {
    }

    public static void handle(OpenCyberdeckPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (!player.hasData(ModAttachments.CYBERWARE)) {
                return;
            }

            PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
            if (data == null) {
                return;
            }

            ItemStack deck = data.getInstalledCyberdeck();
            CyberdeckMenu.open(player, deck, -1, data::setDirty, () -> data.getInstalledCyberdeck() == deck);
        });
    }
}