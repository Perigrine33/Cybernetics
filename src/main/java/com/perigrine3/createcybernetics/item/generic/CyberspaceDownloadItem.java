package com.perigrine3.createcybernetics.item.generic;

import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public abstract class CyberspaceDownloadItem extends Item {

    private static final int DOWNLOAD_DURATION = 40;
    private static final int PROGRESS_BAR_SEGMENTS = 20;

    protected CyberspaceDownloadItem(Properties properties) {
        super(properties);
    }

    protected abstract DustParticleOptions getCategoryParticle();

    protected abstract ChatFormatting getCategoryFormatting();

    protected abstract void completeDownload(ServerPlayer player, ServerLevel level, ItemStack stack);

    protected String dimensionMessage() {
        return "message.createcybernetics.microprogram.cyberspace_only";
    }

    protected boolean canDownload(ServerPlayer player) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable(dimensionMessage()).withStyle(ChatFormatting.RED), true);
            }

            return InteractionResultHolder.fail(stack);
        }

        if (player instanceof ServerPlayer serverPlayer && !canDownload(serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(entity instanceof ServerPlayer player)) return;
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (!level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) return;

        int elapsedTicks = DOWNLOAD_DURATION - remainingUseDuration;
        int percent = Mth.clamp(Math.round((elapsedTicks / (float) DOWNLOAD_DURATION) * 100.0F), 0, 100);
        float progress = percent / 100.0F;

        displayDownloadProgress(player, stack, percent, progress);
        spawnDownloadParticles(serverLevel, player, player.getUsedItemHand(), progress);

        if (remainingUseDuration <= 1) {
            completeDownload(player, serverLevel, stack);
            player.stopUsingItem();
        }
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DOWNLOAD_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return stack;
    }

    private void displayDownloadProgress(ServerPlayer player, ItemStack stack, int percent, float progress) {
        int filledSegments = Mth.clamp(Math.round(progress * PROGRESS_BAR_SEGMENTS), 0, PROGRESS_BAR_SEGMENTS);
        String filled = "█".repeat(filledSegments);
        String empty = "░".repeat(PROGRESS_BAR_SEGMENTS - filledSegments);

        Component message = Component.literal("DOWNLOADING ").withStyle(ChatFormatting.GRAY)
                .append(getName(stack).copy().withStyle(getCategoryFormatting()))
                .append(Component.literal("  [").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(filled).withStyle(getCategoryFormatting()))
                .append(Component.literal(empty).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(percent + "%").withStyle(ChatFormatting.WHITE));

        player.displayClientMessage(message, true);
    }

    private void spawnDownloadParticles(ServerLevel level, ServerPlayer player, InteractionHand hand, float progress) {
        DustParticleOptions particle = getCategoryParticle();
        Vec3 handPos = getHandPosition(player, hand);
        int particleCount = 1 + Mth.floor(progress * 7.0F);

        for (int i = 0; i < particleCount; i++) {
            double x = handPos.x + (player.getRandom().nextDouble() - 0.5D) * 0.18D;
            double y = handPos.y + (player.getRandom().nextDouble() - 0.5D) * 0.12D;
            double z = handPos.z + (player.getRandom().nextDouble() - 0.5D) * 0.18D;

            double xSpeed = (player.getRandom().nextDouble() - 0.5D) * 0.025D;
            double ySpeed = 0.025D + player.getRandom().nextDouble() * (0.025D + progress * 0.035D);
            double zSpeed = (player.getRandom().nextDouble() - 0.5D) * 0.025D;

            level.sendParticles(particle, x, y, z, 0, xSpeed, ySpeed, zSpeed, 1.0D);
        }
    }

    protected void spawnCompletionBurst(ServerLevel level, ServerPlayer player, InteractionHand hand) {
        DustParticleOptions particle = getCategoryParticle();
        Vec3 handPos = getHandPosition(player, hand);

        for (int i = 0; i < 24; i++) {
            double x = handPos.x + (player.getRandom().nextDouble() - 0.5D) * 0.16D;
            double y = handPos.y + (player.getRandom().nextDouble() - 0.5D) * 0.12D;
            double z = handPos.z + (player.getRandom().nextDouble() - 0.5D) * 0.16D;

            double xSpeed = (player.getRandom().nextDouble() - 0.5D) * 0.16D;
            double ySpeed = 0.06D + player.getRandom().nextDouble() * 0.12D;
            double zSpeed = (player.getRandom().nextDouble() - 0.5D) * 0.16D;

            level.sendParticles(particle, x, y, z, 0, xSpeed, ySpeed, zSpeed, 1.0D);
        }
    }

    private Vec3 getHandPosition(ServerPlayer player, InteractionHand hand) {
        Vec3 look = player.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0D, look.z);

        if (horizontalLook.lengthSqr() < 0.0001D) {
            horizontalLook = new Vec3(0.0D, 0.0D, 1.0D);
        } else {
            horizontalLook = horizontalLook.normalize();
        }

        Vec3 right = new Vec3(-horizontalLook.z, 0.0D, horizontalLook.x);
        boolean mainArmRight = player.getMainArm() == HumanoidArm.RIGHT;
        boolean usingRightArm = hand == InteractionHand.MAIN_HAND ? mainArmRight : !mainArmRight;
        double side = usingRightArm ? 1.0D : -1.0D;

        return player.position().add(horizontalLook.scale(0.28D)).add(right.scale(0.34D * side)).add(0.0D, 1.05D, 0.0D);
    }
}
