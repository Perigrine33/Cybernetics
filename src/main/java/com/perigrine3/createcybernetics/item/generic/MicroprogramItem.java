package com.perigrine3.createcybernetics.item.generic;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.quickhack.MicroprogramDefinition;
import com.perigrine3.createcybernetics.component.MicroprogramLibrary;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.List;

public class MicroprogramItem extends CyberspaceDownloadItem {

    private final MicroprogramDefinition definition;

    public MicroprogramItem(Properties properties, MicroprogramDefinition definition) {
        super(properties);
        this.definition = definition;
    }

    public MicroprogramDefinition getDefinition() {
        return definition;
    }

    public ResourceLocation getMicroprogramId() {
        return ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, definition.id());
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.literal(definition.displayName()).withStyle(getCategoryFormatting());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal(getCategoryName()).withStyle(getCategoryFormatting()));
        tooltip.add(Component.translatable("microprogram.createcybernetics." + definition.id() + ".desc").withStyle(getCategoryFormatting()));
        tooltip.add(Component.literal("RAM Cost: " + definition.ramCost()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Hold Right Click to Download").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    protected void completeDownload(ServerPlayer player, ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) return;

        if (!player.hasData(ModAttachments.CYBERWARE)) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.no_cyberdeck").withStyle(ChatFormatting.RED), true);
            return;
        }

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);

        if (data == null || !data.hasSpecificItem(ModItems.BRAINUPGRADES_CYBERDECK.get(), CyberwareSlot.BRAIN)) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.no_cyberdeck").withStyle(ChatFormatting.RED), true);
            return;
        }

        ItemStack libraryShard = data.getCyberdeckStack(PlayerCyberwareData.CYBERDECK_MICROPROGRAM_CHIP_SLOT);

        if (libraryShard.isEmpty() || !libraryShard.is(ModItems.DATA_SHARD_MICROPROGRAMS.get())) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.no_library").withStyle(ChatFormatting.RED), true);
            return;
        }

        ResourceLocation microprogramId = getMicroprogramId();
        MicroprogramLibrary library = MicroprogramDataShardItem.getLibrary(libraryShard);

        if (library.contains(microprogramId)) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.already_downloaded", definition.displayName()).withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        if (library.isFull()) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.library_full").withStyle(ChatFormatting.RED), true);
            return;
        }

        ItemStack updatedShard = libraryShard.copy();

        if (!MicroprogramDataShardItem.addMicroprogram(updatedShard, microprogramId)) return;

        data.setCyberdeckStack(PlayerCyberwareData.CYBERDECK_MICROPROGRAM_CHIP_SLOT, updatedShard);
        data.setDirty();
        ModAttachments.syncCyberware(player);

        spawnCompletionBurst(level, player, player.getUsedItemHand());

        stack.shrink(1);

        player.displayClientMessage(Component.translatable("message.createcybernetics.microprogram.downloaded", definition.displayName()).withStyle(getCategoryFormatting()), true);
    }

    @Override
    protected DustParticleOptions getCategoryParticle() {
        return switch (definition.category()) {
            case TARGET -> new DustParticleOptions(new Vector3f(0.15F, 0.95F, 1.0F), 0.85F);
            case FUNCTION -> new DustParticleOptions(new Vector3f(0.2F, 1.0F, 0.25F), 0.85F);
            case MODIFIER -> new DustParticleOptions(new Vector3f(0.8F, 0.3F, 1.0F), 0.85F);
        };
    }

    private String getCategoryName() {
        return switch (definition.category()) {
            case TARGET -> "TARGET";
            case FUNCTION -> "FUNCTION";
            case MODIFIER -> "MODIFIER";
        };
    }

    @Override
    protected ChatFormatting getCategoryFormatting() {
        return switch (definition.category()) {
            case TARGET -> ChatFormatting.AQUA;
            case FUNCTION -> ChatFormatting.GREEN;
            case MODIFIER -> ChatFormatting.LIGHT_PURPLE;
        };
    }
}
