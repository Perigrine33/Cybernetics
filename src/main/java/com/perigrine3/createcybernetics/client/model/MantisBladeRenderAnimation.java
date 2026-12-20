package com.perigrine3.createcybernetics.client.model;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.client.animation.ArmClawAttackClientAnimation;
import com.perigrine3.createcybernetics.common.capabilities.CyberwareAccess;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.entity.custom.SmasherEntity;
import com.perigrine3.createcybernetics.item.cyberware.arm.MantisBladeItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.entity.animation.json.AnimationHolder;
import net.neoforged.neoforge.client.entity.animation.json.AnimationLoader;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT)
public final class MantisBladeRenderAnimation {
    private static final AnimationHolder POPOUT = AnimationLoader.INSTANCE
            .getAnimationHolder(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "mantis_popout"));
    private static final AnimationHolder POPIN = AnimationLoader.INSTANCE
            .getAnimationHolder(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "mantis_popin"));
    private static final AnimationHolder ATTACK = AnimationLoader.INSTANCE
            .getAnimationHolder(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "mantis_attack"));
    private static final AnimationHolder SLAM = AnimationLoader.INSTANCE
            .getAnimationHolder(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "mantis_slam"));
    private static final Map<LivingEntity, Map<Socket, Playback>> ACTIVE = new WeakHashMap<>();
    private static final CyberwareSlot[] ARMS = {CyberwareSlot.LARM, CyberwareSlot.RARM};

    private MantisBladeRenderAnimation() {}

    private record Socket(CyberwareSlot slot, int index) {}
    private record Playback(Item item, boolean enabled, int toggledAt) {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity entity) || !entity.level().isClientSide) return;
        var data = entity instanceof Player
                ? entity.getExistingDataOrNull(ModAttachments.CYBERWARE)
                : entity.getExistingDataOrNull(ModMobAttachments.CYBERENTITY_CYBERWARE);
        if (data == null) return;

        // Observe changes even when that arm is outside the camera view.
        for (CyberwareSlot slot : ARMS) {
            for (int index = 0; index < slot.size; index++) {
                var implant = data.get(slot, index);
                if (implant != null && implant.getItem().getItem() instanceof MantisBladeItem) {
                    observe(entity, slot, index, implant.getItem().getItem(), CyberwareAccess.isEnabled(entity, slot, index));
                } else {
                    var sockets = ACTIVE.get(entity);
                    if (sockets != null) sockets.remove(new Socket(slot, index));
                }
            }
        }
        var sockets = ACTIVE.get(entity);
        if (sockets != null && sockets.isEmpty()) ACTIVE.remove(entity);
    }

    public static void apply(MantisBladeAttachmentModel model, LivingEntity entity, CyberwareSlot slot,
                             int index, Item item, boolean enabled, float partialTick) {
        Playback playback = observe(entity, slot, index, item, enabled);
        if (enabled && applyAttackPose(model, entity, slot, partialTick)) return;
        var popout = POPOUT.get();
        var transition = (enabled ? POPOUT : POPIN).get();
        float elapsedTicks = entity.tickCount - playback.toggledAt() + partialTick;
        if (playback.toggledAt() >= 0 && elapsedTicks >= 0.0F && elapsedTicks < transition.lengthInSeconds() * 20) {
            model.applyPose(transition, Math.round(elapsedTicks * 50));
        } else {
            model.applyPose(popout, enabled ? Math.round(popout.lengthInSeconds() * 1000) : 0);
        }
    }

    private static boolean applyAttackPose(MantisBladeAttachmentModel model, LivingEntity entity, CyberwareSlot slot,
                                           float partialTick) {
        if (entity instanceof AbstractClientPlayer player) {
            var frame = ArmClawAttackClientAnimation.bladeFrame(player, slot, partialTick);
            if (frame == null) return false;
            model.applyPose((frame.slam() ? SLAM : ATTACK).get(), frame.elapsedMillis());
            return true;
        }
        if (entity instanceof SmasherEntity smasher) {
            if (smasher.smashAttackAnimationState.isStarted()) {
                return applySmasherPose(model, SLAM, smasher.smashAttackAnimationState.getAccumulatedTime(),
                        0, SmasherEntity.AttackAnimation.SMASHATTACK.hitTick() * 50, 958, 375);
            }
            if (smasher.grabAndSlamAnimationState.isStarted()) {
                return applySmasherPose(model, SLAM, smasher.grabAndSlamAnimationState.getAccumulatedTime(),
                        542, SmasherEntity.AttackAnimation.GRAB_AND_SLAM.hitTick() * 50, 1667, 375);
            }
            if (slot == CyberwareSlot.LARM && smasher.knockbackAnimationState.isStarted()) {
                return applySmasherPose(model, ATTACK, smasher.knockbackAnimationState.getAccumulatedTime(),
                        250, SmasherEntity.AttackAnimation.KNOCKBACK.hitTick() * 50, 1500, 292);
            }
            return false;
        }

        float swing = entity.getAttackAnim(partialTick);
        HumanoidArm arm = entity.swingingArm == InteractionHand.OFF_HAND ? entity.getMainArm().getOpposite() : entity.getMainArm();
        if (swing <= 0 || slot != (arm == HumanoidArm.LEFT ? CyberwareSlot.LARM : CyberwareSlot.RARM)) return false;
        model.applyPose(ATTACK.get(), Math.round(swing * 292));
        return true;
    }

    private static boolean applySmasherPose(MantisBladeAttachmentModel model, AnimationHolder clip,
                                            long time, int start, int impact, int end, int recovery) {
        if (time < start || time >= end) return false;
        float frame = time < impact
                ? Mth.lerp((float) (time - start) / (impact - start), 0.0F, 208.3F)
                : Mth.lerp((float) (time - impact) / (end - impact), 208.3F, recovery);
        model.applyPose(clip.get(), Math.round(frame));
        return true;
    }

    private static Playback observe(LivingEntity entity, CyberwareSlot slot, int index, Item item, boolean enabled) {
        var sockets = ACTIVE.computeIfAbsent(entity, ignored -> new HashMap<>());
        var socket = new Socket(slot, index);
        var playback = sockets.get(socket);
        if (playback == null || playback.item() != item) {
            playback = new Playback(item, enabled, -1);
            sockets.put(socket, playback);
        } else if (playback.enabled() != enabled) {
            playback = new Playback(item, enabled, entity.tickCount);
            sockets.put(socket, playback);
        }
        return playback;
    }
}
