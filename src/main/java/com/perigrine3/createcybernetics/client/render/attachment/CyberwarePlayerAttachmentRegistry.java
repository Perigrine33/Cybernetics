package com.perigrine3.createcybernetics.client.render.attachment;

import net.minecraft.client.player.AbstractClientPlayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class CyberwarePlayerAttachmentRegistry {

    private static final List<CyberwarePlayerAttachmentProvider> PROVIDERS = new CopyOnWriteArrayList<>();
    private static final Map<AbstractClientPlayer, CachedAttachments> CACHE = new WeakHashMap<>();
    private static volatile int PROVIDER_VERSION = 0;

    private record CachedAttachments(int tickCount, int providerVersion, List<CyberwarePlayerAttachment> attachments) {}

    private CyberwarePlayerAttachmentRegistry() {}

    public static void register(CyberwarePlayerAttachmentProvider provider) {
        if (provider == null || PROVIDERS.contains(provider)) return;
        PROVIDERS.add(provider);
        PROVIDER_VERSION++;
    }

    public static List<CyberwarePlayerAttachment> getAttachments(AbstractClientPlayer player) {
        if (player == null || PROVIDERS.isEmpty()) {
            return Collections.emptyList();
        }

        int tick = player.tickCount;
        int version = PROVIDER_VERSION;
        CachedAttachments cached = CACHE.get(player);
        if (cached != null && cached.tickCount == tick && cached.providerVersion == version) {
            return cached.attachments;
        }

        List<CyberwarePlayerAttachment> attachments = new ArrayList<>();

        for (CyberwarePlayerAttachmentProvider provider : PROVIDERS) {
            if (provider == null) continue;

            try {
                List<CyberwarePlayerAttachment> provided = provider.getAttachments(player);

                if (provided != null && !provided.isEmpty()) {
                    attachments.addAll(provided);
                }
            } catch (Throwable ignored) {}
        }

        List<CyberwarePlayerAttachment> result = attachments.isEmpty()
                ? Collections.emptyList()
                : Collections.unmodifiableList(attachments);
        CACHE.put(player, new CachedAttachments(tick, version, result));
        return result;
    }
}