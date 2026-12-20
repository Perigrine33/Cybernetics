package com.perigrine3.createcybernetics.client.animation;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.effects.ArmClawAttackAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ArmClawAttackClientAnimation {
    private static final ResourceLocation ANIMATIONS = ResourceLocation.fromNamespaceAndPath(
            CreateCybernetics.MODID, "animations/player.armclaw_attacks.json");
    private static final Gson GSON = new Gson();
    private static final Map<AbstractClientPlayer, Playback> PLAYING = new WeakHashMap<>();
    private static Map<ArmClawAttackAnimation, Clip> clips = Map.of();
    private static final float ATTACK_RECOVERY = 0.2917F;
    private static final float SLAM_RECOVERY = 0.375F;

    private ArmClawAttackClientAnimation() {}

    @SubscribeEvent
    public static void registerReloadListener(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) ArmClawAttackClientAnimation::reload);
    }

    private static void reload(ResourceManager resources) {
        try (var reader = resources.getResourceOrThrow(ANIMATIONS).openAsReader()) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null) throw new JsonParseException("Missing arm claw animation clips");

            var loaded = new EnumMap<ArmClawAttackAnimation, Clip>(ArmClawAttackAnimation.class);
            for (var animation : ArmClawAttackAnimation.values()) {
                if (animation.clip() == null) continue;
                Clip clip = GSON.fromJson(root.get(animation.clip()), Clip.class);
                if (clip == null || !clip.isValid()) throw new JsonParseException("Invalid clip " + animation.clip());
                loaded.put(animation, clip);
            }
            clips = loaded;
            PLAYING.clear();
        } catch (IOException | JsonParseException e) {
            CreateCybernetics.LOGGER.warn("Could not load player animations from {}", ANIMATIONS, e);
        }
    }

    public static void play(int playerId, ArmClawAttackAnimation animation) {
        var level = Minecraft.getInstance().level;
        boolean singleStrike = animation.clip() == null;
        Clip clip = clips.get(singleStrike ? ArmClawAttackAnimation.DOUBLE_ARM : animation);
        if (clip != null && level != null
                && level.getEntity(playerId) instanceof AbstractClientPlayer player) {
            PLAYING.put(player, new Playback(animation, clip, player.tickCount));
            if (singleStrike) {
                boolean left = animation == ArmClawAttackAnimation.MANTIS_LEFT;
                player.swinging = false;
                player.swing(left == (player.getMainArm() == HumanoidArm.LEFT)
                        ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, false);
            }
        }
    }

    public static void apply(PlayerModel<?> model, AbstractClientPlayer player, float ageInTicks) {
        if (PlayerAnimationPoseState.isFirstPerson(model)) return;

        Playback playback = PLAYING.get(player);
        if (playback == null) return;

        Clip clip = playback.clip();
        Key[] singleArm = playback.singleArm();
        float start = singleArm == null ? 0.0F : singleArm[0].time();
        float duration = singleArm == null ? clip.duration() : singleArm[singleArm.length - 1].time() - start;
        float time = (ageInTicks - playback.startTick()) / 20.0F;
        if (time >= duration || !player.isAlive()) {
            PLAYING.remove(player);
            return;
        }
        if (time < 0.0F) return;

        PlayerAnimationPoseState.beginEffect(model, PlayerAnimationPoseState.Effect.ARM_CLAW_ATTACK);
        float blend = Mth.clamp(Math.min(time, duration - time) * 20.0F, 0.0F, 1.0F);
        if (singleArm == null || singleArm == clip.leftArm()) {
            applyTrack(model.leftArm, clip.leftArm(), time + start, blend);
        }
        if (singleArm == null || singleArm == clip.rightArm()) {
            applyTrack(model.rightArm, clip.rightArm(), time + start, blend);
        }
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightSleeve.copyFrom(model.rightArm);
    }

    public static BladeFrame bladeFrame(AbstractClientPlayer player, CyberwareSlot slot, float partialTick) {
        Playback playback = PLAYING.get(player);
        if (playback == null || !player.isAlive()) return null;

        float time = (player.tickCount - playback.startTick() + partialTick) / 20.0F;
        if (time < 0.0F) return null;
        Key[] arm = slot == CyberwareSlot.LARM ? playback.clip().leftArm() : playback.clip().rightArm();
        Key[] singleArm = playback.singleArm();
        if (singleArm != null) {
            if (singleArm != arm) return null;
            time += arm[0].time();
        }
        if (time < arm[0].time() || time >= arm[arm.length - 1].time()) return null;

        boolean slam = playback.animation() == ArmClawAttackAnimation.SLAM;
        return new BladeFrame(slam, Math.round(bladeTime(arm, time, slam) * 1000));
    }

    private static float bladeTime(Key[] arm, float time, boolean slam) {
        float end = arm[arm.length - 1].time();
        float recovery = slam ? SLAM_RECOVERY : ATTACK_RECOVERY;
        if (arm.length < (slam ? 5 : 4)) return remap(time, arm[0].time(), end, 0.0F, recovery);
        if (time < arm[1].time()) return remap(time, arm[0].time(), arm[1].time(), 0.0F, 0.0833F);
        if (time < arm[2].time()) return remap(time, arm[1].time(), arm[2].time(), 0.0833F, 0.2083F);
        // The slam holds its impact pose before the arms start their recovery.
        return remap(time, arm[slam ? 3 : 2].time(), end, 0.2083F, recovery);
    }

    private static float remap(float time, float from, float to, float start, float end) {
        return Mth.clampedLerp(start, end, (time - from) / (to - from));
    }

    private static void applyTrack(ModelPart part, Key[] keys, float time, float blend) {
        Key start = keys[0];
        Key end = start;
        for (int index = 1; time > end.time() && index < keys.length; index++) {
            start = end;
            end = keys[index];
        }

        float progress = start == end ? 0.0F : Mth.clamp((time - start.time()) / (end.time() - start.time()), 0.0F, 1.0F);
        part.xRot = Mth.lerp(blend, part.xRot, Mth.lerp(progress, start.x(), end.x()) * Mth.DEG_TO_RAD);
        part.yRot = Mth.lerp(blend, part.yRot, Mth.lerp(progress, start.y(), end.y()) * Mth.DEG_TO_RAD);
        part.zRot = Mth.lerp(blend, part.zRot, Mth.lerp(progress, start.z(), end.z()) * Mth.DEG_TO_RAD);
    }

    public record BladeFrame(boolean slam, long elapsedMillis) {}

    private record Playback(ArmClawAttackAnimation animation, Clip clip, int startTick) {
        Key[] singleArm() {
            return switch (animation) {
                case MANTIS_LEFT -> clip.leftArm();
                case MANTIS_RIGHT -> clip.rightArm();
                default -> null;
            };
        }
    }

    private record Clip(float duration, Key[] leftArm, Key[] rightArm) {
        boolean isValid() {
            return Float.isFinite(duration) && duration > 0 && validTrack(leftArm) && validTrack(rightArm);
        }

        private boolean validTrack(Key[] track) {
            if (track == null || track.length == 0) return false;
            float previous = -1.0F;
            for (Key key : track) {
                if (key == null || !Float.isFinite(key.time()) || key.time() < 0 || key.time() > duration
                        || key.time() <= previous || !Float.isFinite(key.x()) || !Float.isFinite(key.y()) || !Float.isFinite(key.z())) {
                    return false;
                }
                previous = key.time();
            }
            return true;
        }
    }

    private record Key(float time, float x, float y, float z) {}
}
