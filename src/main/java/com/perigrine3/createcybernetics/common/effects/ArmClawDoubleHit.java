package com.perigrine3.createcybernetics.common.effects;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.enchantment.MantisBladeAttack;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class ArmClawDoubleHit {
    // The two contact keyframes in the slowed double-arm clip are five ticks apart.
    private static final int FOLLOW_UP_DELAY = 5;
    private static final double FOLLOW_UP_REACH_GRACE = 1.0;
    private static final Map<UUID, Deque<FollowUp>> PENDING = new HashMap<>();

    private ArmClawDoubleHit() {}

    private record FollowUp(ResourceKey<Level> dimension, UUID target, long tick, DamageSource source,
                            float damage, ItemStack blade) {}

    public static void queue(ServerPlayer player, LivingEntity target, DamageSource source, float damage) {
        if (!canTakeFollowUp(target) || damage <= 0.0F) return;

        var followUp = new FollowUp(player.level().dimension(), target.getUUID(),
                player.level().getGameTime() + FOLLOW_UP_DELAY, source, damage, MantisBladeAttack.weapon(player).copy());
        PENDING.computeIfAbsent(player.getUUID(), ignored -> new ArrayDeque<>()).addLast(followUp);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        Deque<FollowUp> hits = PENDING.get(player.getUUID());
        if (hits == null) return;
        if (!player.isAlive()) {
            hits.clear();
        }
        while (!hits.isEmpty() && hits.peekFirst().tick() <= player.level().getGameTime()) {
            strike(player, hits.removeFirst());
        }
        if (hits.isEmpty()) PENDING.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimensionChanged(PlayerEvent.PlayerChangedDimensionEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide()) return;

        // Loot has been generated for this life. Discard strikes queued before that death.
        for (Deque<FollowUp> hits : PENDING.values()) {
            hits.removeIf(hit -> hit.dimension().equals(target.level().dimension())
                    && hit.target().equals(target.getUUID()));
        }
    }

    private static boolean canTakeFollowUp(LivingEntity target) {
        return target.isAlive() && target.deathTime == 0;
    }

    private static void strike(ServerPlayer player, FollowUp hit) {
        var level = player.serverLevel();
        if (!level.dimension().equals(hit.dimension())) return;
        if (!(level.getEntity(hit.target()) instanceof LivingEntity target) || !canTakeFollowUp(target)
                || !player.canInteractWithEntity(target, FOLLOW_UP_REACH_GRACE) || !player.hasLineOfSight(target)
                || ArmClawAttackAnimation.forHit(player, target) != ArmClawAttackAnimation.DOUBLE_ARM) return;

        MantisBladeAttack.withWeapon(player, hit.blade(), () -> {
            int priorHurtCooldown = target.invulnerableTime;
            boolean landed;
            try {
                target.invulnerableTime = Math.min(priorHurtCooldown, 10);
                landed = target.hurt(hit.source(), hit.damage());
            } finally {
                target.invulnerableTime = Math.max(priorHurtCooldown, target.invulnerableTime);
            }
            if (landed) EnchantmentHelper.doPostAttackEffects(level, target, hit.source());
        });
    }
}
