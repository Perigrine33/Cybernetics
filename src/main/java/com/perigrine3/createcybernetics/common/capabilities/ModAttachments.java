package com.perigrine3.createcybernetics.common.capabilities;

import com.perigrine3.createcybernetics.CreateCybernetics;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

public final class ModAttachments {

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CreateCybernetics.MODID);

    public static final AttachmentType<PlayerCyberwareData> CYBERWARE =
            AttachmentType.builder(holder -> {
                        boolean clientPlayer = holder instanceof Player player && player.level().isClientSide;
                        PlayerCyberwareData data = new PlayerCyberwareData(clientPlayer);
                        if (holder instanceof ServerPlayer player && player.isFakePlayer()) {
                            data.resetToDefaultOrgans();
                        }
                        return data;
                    })
                    .serialize(new IAttachmentSerializer<CompoundTag, PlayerCyberwareData>() {
                        @Override
                        public PlayerCyberwareData read(IAttachmentHolder holder, CompoundTag tag, HolderLookup.Provider provider) {
                            PlayerCyberwareData data = new PlayerCyberwareData();
                            data.deserializeNBT(tag, provider);
                            return data;
                        }

                        @Override
                        public @Nullable CompoundTag write(PlayerCyberwareData data, HolderLookup.Provider provider) {
                            return data.serializeNBT(provider);
                        }
                    })
                    .sync(new CyberwareSyncHandler())
                    .build();

    public static void syncCyberware(ServerPlayer player) {
        if (player == null) return;
        PlayerCyberwareData data = player.getData(CYBERWARE);
        player.syncData(CYBERWARE);
        if (data != null) {
            data.markSynced(player.level().getGameTime());
            data.clean();
        }
    }

    private static final class CyberwareSyncHandler implements AttachmentSyncHandler<PlayerCyberwareData> {

        @Override
        public void write(RegistryFriendlyByteBuf buf, PlayerCyberwareData attachment, boolean initialSync) {
            attachment.writeSync(buf, initialSync);
        }

        @Override
        public @Nullable PlayerCyberwareData read(
                IAttachmentHolder holder,
                RegistryFriendlyByteBuf buf,
                @Nullable PlayerCyberwareData previousValue
        ) {
            PlayerCyberwareData out = (previousValue != null) ? previousValue : new PlayerCyberwareData();

            if (buf.readBoolean()) {
                out.readResources(buf);
                return out;
            }

            CompoundTag tag = buf.readNbt();
            if (tag != null) {
                out.deserializeNBT(tag, buf.registryAccess());
            }
            return out;
        }

        @Override
        public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
            return true;
        }
    }

    public static void register(IEventBus bus) {
        ATTACHMENTS.register("cyberware", () -> CYBERWARE);
        ATTACHMENTS.register(bus);
    }

    private ModAttachments() {}
}
