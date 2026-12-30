package com.perigrine3.createcybernetics.expansion.state;

import com.perigrine3.createcybernetics.expansion.ExpansionConfig;
import com.perigrine3.createcybernetics.expansion.ExpansionIds;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Registers and manages the {@link ExpansionPlayerState} NeoForge attachment.
 * Network synchronization is handled externally via dirty-flag S2C payloads.
 */
public final class ExpansionAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ExpansionIds.MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ExpansionPlayerState>> EXPANSION_STATE =
            ATTACHMENTS.register("expansion_state", () -> AttachmentType.builder(ExpansionPlayerState::new)
                    .serialize(new IAttachmentSerializer<CompoundTag, ExpansionPlayerState>() {
                        @Override
                        public ExpansionPlayerState read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                            ExpansionPlayerState state = new ExpansionPlayerState();
                            state.deserializeNBT(tag, provider);
                            return state;
                        }

                        @Override
                        public @Nullable CompoundTag write(ExpansionPlayerState state, HolderLookup.Provider provider) {
                            return state.serializeNBT(provider);
                        }
                    })
                    .build());

    private static volatile @Nullable Consumer<ServerPlayer> syncHandler;

    private ExpansionAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    public static ExpansionPlayerState get(Player player) {
        return player.getData(EXPANSION_STATE);
    }

    public static void markDirty(Player player) {
        get(player).markDirty();
    }

    public static void setSyncHandler(Consumer<ServerPlayer> handler) {
        syncHandler = handler;
    }

    public static void syncNow(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ExpansionPlayerState state = get(player);
        Consumer<ServerPlayer> handler = syncHandler;
        if (handler != null) {
            handler.accept(player);
        }
        state.markSynced(player.level().getGameTime());
        state.clearDirty();
    }

    public static void syncIfDirty(ServerPlayer player) {
        if (player == null) {
            return;
        }
        ExpansionPlayerState state = get(player);
        if (!state.isDirty()) {
            return;
        }
        int interval = ExpansionConfig.SPEC.isLoaded()
                ? ExpansionConfig.OVERHEAT.syncIntervalTicks.get()
                : 10;
        long gameTime = player.level().getGameTime();
        long lastSync = state.getLastSyncGameTime();
        if (lastSync == Long.MIN_VALUE || gameTime < lastSync || (gameTime - lastSync) >= interval) {
            syncNow(player);
        }
    }
}
