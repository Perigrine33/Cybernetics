package com.perigrine3.createcybernetics.item.generic;

import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.quickhack.IceModule;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.joml.Vector3f;

import java.util.List;

public final class IceModuleInstallerItem extends CyberspaceDownloadItem {

    private final IceModule module;

    public IceModuleInstallerItem(Properties properties, IceModule module) {
        super(properties);
        this.module = module;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(module.description());
        tooltip.add(Component.translatable("tooltip.createcybernetics.ice.download").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected String dimensionMessage() {
        return "message.createcybernetics.ice.cyberspace";
    }

    @Override
    protected boolean canDownload(ServerPlayer player) {
        ItemStack implant = IceModule.implant(player);
        if (implant.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.ice.missing").withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (IceModule.read(implant) == module) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.ice.same", module.name()), true);
            return false;
        }
        return true;
    }

    @Override
    protected void completeDownload(ServerPlayer player, ServerLevel level, ItemStack stack) {
        if (stack.isEmpty() || !canDownload(player)) return;
        module.install(IceModule.implant(player));
        player.getData(ModAttachments.CYBERWARE).setDirty();
        ModAttachments.syncCyberware(player);
        stack.shrink(1);
        spawnCompletionBurst(level, player, player.getUsedItemHand());
        player.displayClientMessage(Component.translatable("message.createcybernetics.ice.installed", module.name()).withStyle(module.color), true);
    }

    @Override
    protected ChatFormatting getCategoryFormatting() {
        return module.color;
    }

    @Override
    protected DustParticleOptions getCategoryParticle() {
        int rgb = module.color.getColor();
        return new DustParticleOptions(new Vector3f((rgb >> 16) / 255F, ((rgb >> 8) & 255) / 255F, (rgb & 255) / 255F), 0.85F);
    }
}
