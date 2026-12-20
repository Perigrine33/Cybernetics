package com.perigrine3.createcybernetics.client;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.screen.custom.cyberdeck.CyberdeckQuickhackWheelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT)
public final class QuickhackClientOutline {
    private static final int PREVIEW_BLUE = 0x329BFF;
    private static final int ACTIVE_RED = 0xFF3232;
    public static final int NO_OUTLINE = -1;
    private static final Map<Integer, Integer> CAST_TARGETS = new HashMap<>();
    private static ClientLevel level;
    private static Entity preview;

    private QuickhackClientOutline() {}

    private static void updateLevel(ClientLevel current) {
        if (level == current) return;
        level = current;
        CAST_TARGETS.clear();
        preview = null;
    }

    public static void updateCast(int castId, int entityId) {
        updateLevel(Minecraft.getInstance().level);
        if (entityId < 0) {
            CAST_TARGETS.remove(castId);
        } else if (level != null) {
            CAST_TARGETS.put(castId, entityId);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        updateLevel(mc.level);
        preview = mc.player != null && mc.screen == null && CyberdeckQuickhackWheelScreen.isOpen()
                && !mc.player.getCooldowns().isOnCooldown(ModItems.BRAINUPGRADES_CYBERDECK.get())
                ? CyberdeckQuickhackWheelScreen.getValidTarget(mc) : null;
    }

    public static int color(Entity entity) {
        if (!(entity instanceof LivingEntity) || entity.level() != level || !entity.isAlive()) return NO_OUTLINE;
        if (CAST_TARGETS.containsValue(entity.getId())) return ACTIVE_RED;
        return entity == preview && CyberdeckQuickhackWheelScreen.isOpen() ? PREVIEW_BLUE : NO_OUTLINE;
    }
}
