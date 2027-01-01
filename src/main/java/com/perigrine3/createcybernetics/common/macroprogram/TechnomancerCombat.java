package com.perigrine3.createcybernetics.common.macroprogram;

import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.quickhack.CybermobQuickhacks;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.macroprogram.MaterializedMacroprogramBowItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.perigrine3.createcybernetics.common.macroprogram.MacroprogramRegistry.*;

/**
 * Server-side combat for a Technomancer in cyberspace. All times are in entity ticks.
 */
public final class TechnomancerCombat {

    private static final int MAX_RAM = 24;
    private final TechnomancerEntity mob;
    private final Map<MacroprogramDefinition, Integer> readyAt = new HashMap<>();
    private int ram = MAX_RAM;
    private int nextAction;
    private int firewallUntil;
    private int blockUntil;
    private int nextBlock;
    private MacroprogramDefinition windingUp;
    private int releaseAt;
    private ServerPlayer tracked;
    private int nextFlank;
    private int flankSide = 1;
    private Vec3 lastPosition;
    private Vec3 velocity = Vec3.ZERO;

    public TechnomancerCombat(TechnomancerEntity mob) {
        this.mob = mob;
    }

    public boolean reflecting() {
        return mob.tickCount < blockUntil && mob.inCyberspace() && !mob.hasEffect(ModEffects.EMP);
    }

    public boolean committedToMelee() {
        return windingUp == BIT_CRUSHER;
    }

    private static boolean guarded(TechnomancerEntity mob, ServerPlayer player) {
        if (player.getUseItem().is(ModItems.MATERIALIZED_FIREWALL.get())) return true;
        if (!player.isBlocking()) return false;
        Vec3 towardMob = mob.position().subtract(player.position()).multiply(1, 0, 1);
        return player.getLookAngle().dot(towardMob) > 0;
    }

    // Keep the same side while circling. Reverse only when the route is obstructed.
    public boolean flankIfGuarded(ServerPlayer player) {
        if (!guarded(mob, player)) return false;
        if (mob.tickCount < nextFlank) {
            return !mob.getNavigation().isDone();
        }
        nextFlank = mob.tickCount + 24;
        Vec3 radial = mob.position().subtract(player.position()).multiply(1, 0, 1).normalize();
        for (int i = 0; i < 2; i++) {
            Vec3 side = radial.yRot(flankSide * 0.65F).scale(13);
            Vec3 point = player.position().add(side);
            var path = mob.getNavigation().createPath(point.x, point.y, point.z, 0);
            if (path != null && path.canReach() && mob.getNavigation().moveTo(path, 1.0)) return true;
            flankSide = -flankSide;
        }
        return false;
    }

    public void tick(ServerLevel level) {
        int now = mob.tickCount;
        if (now % 20 == 0) {
            ram = Math.min(MAX_RAM, ram + 1);
        }
        if (now % 2 != 0) return;
        if (!(mob.getTarget() instanceof ServerPlayer player) || !player.isAlive() || !mob.canAttack(player)
                || player.isCreative() || player.isSpectator() || mob.hasEffect(ModEffects.EMP)
                || !CybermobQuickhacks.hasWorkingDeck(mob, mob.getData(ModMobAttachments.CYBERENTITY_CYBERWARE))) {
            reset();
            return;
        }

        if (player != tracked) {
            reset();
            tracked = player;
            lastPosition = player.position();
        }
        Vec3 step = player.position().subtract(lastPosition).scale(0.5);
        lastPosition = player.position();
        velocity = step.lengthSqr() > 1 ? Vec3.ZERO : velocity.lerp(step.multiply(1, 0, 1), 0.55);
        double distance = mob.distanceTo(player);
        boolean visible = mob.getSensing().hasLineOfSight(player);
        boolean protectedTarget = guarded(mob, player);

        if (blockUntil > 0) {
            if (reflecting()) return;
            clearHands();
            blockUntil = 0;
        }

        // Parry a real incoming shot, or a close swing. Do not hold a shield up indefinitely.
        if (now >= nextBlock && (now < firewallUntil || ready(FIREWALL))
                && ((visible && distance < 3.5 && player.swinging && !protectedTarget) || incomingShot(level))) {
            clearHands();
            if (now >= firewallUntil) {
                spend(FIREWALL);
                firewallUntil = now + FIREWALL.activeTicks();
            }
            equip(EquipmentSlot.OFFHAND, new ItemStack(ModItems.MATERIALIZED_FIREWALL.get()));
            mob.startUsingItem(InteractionHand.OFF_HAND);
            blockUntil = now + 16;
            nextBlock = now + 64;
            nextAction = blockUntil;
            return;
        }

        if (windingUp != null) {
            boolean melee = committedToMelee();
            if (!visible || protectedTarget || distance > 25 || (!melee && mob.isWithinMeleeAttackRange(player))) {
                clearHands();
            } else if (now >= releaseAt) {
                if (melee && mob.isWithinMeleeAttackRange(player)) {
                    mob.swing(InteractionHand.MAIN_HAND);
                    if (mob.doHurtTarget(player)) {
                        player.knockback(0.6, mob.getX() - player.getX(), mob.getZ() - player.getZ());
                    }
                    spend(BIT_CRUSHER);
                } else if (!melee && mob.getMainHandItem().getItem() instanceof MaterializedMacroprogramBowItem bow) {
                    bow.fireAt(level, mob, player, velocity);
                    spend(windingUp);
                }
                clearHands();
                nextAction = now + (melee ? 22 : 32);
            }
            return;
        }

        float missing = mob.getMaxHealth() - mob.getHealth();
        boolean critical = mob.getHealth() <= mob.getMaxHealth() * 0.30F;
        boolean slowed = player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (ready(RECOVERY) && shouldRecover(missing, critical, !visible || protectedTarget || slowed, distance)) {
            spend(RECOVERY);
            mob.heal(MacroprogramExecutionManager.RECOVERY_HEAL_AMOUNT);
            mob.showCast();
            level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getEyeY(), mob.getZ(), 5, 0.4, 0.3, 0.4, 0.01);
            nextAction = now + 20;
            return;
        }

        if (now < nextAction || !visible || distance > 25 || protectedTarget) return;
        boolean rushing = velocity.dot(mob.position().subtract(player.position()).normalize()) > 0.12;
        int reserve = missing >= 6 && now >= readyAt.getOrDefault(RECOVERY, 0) ? RECOVERY.ramCost() : 0;
        var attack = selectAttack(mob.isWithinMeleeAttackRange(player), slowed, rushing || distance < 9 || player.isSprinting(),
                ram - reserve, ready(DDOS), ready(PING));
        if (attack == BIT_CRUSHER) {
            prepare(attack, new ItemStack(ModItems.MATERIALIZED_BIT_CRUSHER.get()), 6);
        } else if (attack == DDOS) prepare(attack, new ItemStack(ModItems.MATERIALIZED_DDOS.get()), 12);
        else if (attack == PING) prepare(attack, new ItemStack(ModItems.MATERIALIZED_PING.get()), 16);
    }

    static boolean shouldRecover(float missing, boolean critical, boolean safe, double distance) {
        return missing >= MacroprogramExecutionManager.RECOVERY_HEAL_AMOUNT && (critical || safe || distance >= 8);
    }

    static MacroprogramDefinition selectAttack(boolean melee, boolean slowed, boolean mobile, int available,
                                               boolean ddosReady, boolean pingReady) {
        if (melee) {
            return available >= BIT_CRUSHER.ramCost() ? BIT_CRUSHER : null;
        }
        if (!slowed && mobile && ddosReady && available >= DDOS.ramCost()) return DDOS;
        return pingReady && available >= PING.ramCost() ? PING : null;
    }

    private boolean incomingShot(ServerLevel level) {
        Vec3 center = mob.getBoundingBox().getCenter();
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, mob.getBoundingBox().inflate(12))) {
            if (shot.getOwner() != tracked) continue;
            Vec3 motion = shot.getDeltaMovement();
            if (onCollisionCourse(center.subtract(shot.position()), motion)) return true;
        }
        return false;
    }

    static boolean onCollisionCourse(Vec3 offset, Vec3 motion) {
        if (motion.lengthSqr() < 0.01) return false;
        double time = offset.dot(motion) / motion.lengthSqr();
        return time > 0 && time <= 8 && offset.subtract(motion.scale(time)).lengthSqr() < 1.6;
    }

    private void prepare(MacroprogramDefinition program, ItemStack item, int ticks) {
        windingUp = program;
        releaseAt = mob.tickCount + ticks;
        equip(EquipmentSlot.MAINHAND, item);
        if (item.getItem() instanceof BowItem) {
            mob.startUsingItem(InteractionHand.MAIN_HAND);
        }
        mob.showCast();
    }

    private boolean ready(MacroprogramDefinition program) {
        return ram >= program.ramCost() && mob.tickCount >= readyAt.getOrDefault(program, 0);
    }

    private void spend(MacroprogramDefinition program) {
        ram -= program.ramCost();
        // Ping supplies the hunter's repeatable ranged attack. Other programs use their registered cooldowns.
        int cooldown = program == PING ? 44 : program.activeTicks() + program.cooldownTicks();
        readyAt.put(program, mob.tickCount + cooldown);
    }

    private void equip(EquipmentSlot slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0);
    }

    private void clearHands() {
        if (windingUp == null && blockUntil == 0) return;
        mob.stopUsingItem();
        if (windingUp != null) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (blockUntil > 0) {
            mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        }
        windingUp = null;
    }

    private void reset() {
        clearHands();
        blockUntil = 0;
        tracked = null;
        velocity = Vec3.ZERO;
    }
}
