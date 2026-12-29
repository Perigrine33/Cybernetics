package com.perigrine3.createcybernetics.common.capabilities;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class CyberwareAttachmentSyncEvents {

    private static final long NON_LOADOUT_SYNC_INTERVAL_TICKS = 10L;

    private CyberwareAttachmentSyncEvents() {}

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ModAttachments.syncCyberware(sp);
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ModAttachments.syncCyberware(sp);
    }

    // StartTracking is intentionally not subscribed: NeoForge 1.21.1 automatically sends synced
    // attachments (via AttachmentSyncHandler#sendToPlayer) only to the newly tracking player on
    // entity pairing. Calling syncData(CYBERWARE) there broadcast full NBT to every tracker.

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.level().isClientSide) return;

        PlayerCyberwareData data = sp.getData(ModAttachments.CYBERWARE);
        if (!data.isDirty()) return;

        long now = sp.level().getGameTime();
        long last = data.getLastSyncGameTime();
        boolean structuralChange = data.getLoadoutVersion() != data.getLastSyncedLoadoutVersion()
                || data.getChipwareVersion() != data.getLastSyncedChipwareVersion();
        boolean intervalElapsed = (last == Long.MIN_VALUE) || (now < last) || (now - last >= NON_LOADOUT_SYNC_INTERVAL_TICKS);

        if (structuralChange || intervalElapsed) {
            ModAttachments.syncCyberware(sp);
        }
    }
}
