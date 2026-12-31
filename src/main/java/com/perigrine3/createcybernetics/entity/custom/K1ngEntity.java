package com.perigrine3.createcybernetics.entity.custom;

import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.ai.goal.GroundPatrolGoal;
import com.perigrine3.createcybernetics.particle.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class K1ngEntity extends CyberspaceBossEntity {

    private static final int MIMIC_COUNT = 15;
    private static final double HEALTH = 1200;
    private final K1ngMimicEntity[] mimics = new K1ngMimicEntity[MIMIC_COUNT];
    private final int[] retryAt = new int[MIMIC_COUNT];
    private int initialDelay = 40;

    public K1ngEntity(EntityType<? extends K1ngEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return bossAttributes(HEALTH, 22, 12, 0.16)
                .add(Attributes.ATTACK_KNOCKBACK, 2.5D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    public double getAttributeValue(Holder<Attribute> attribute) {
        double value = super.getAttributeValue(attribute);
        // Vanilla clamps the calculated maximum to 1024, even with a higher base.
        if (attribute == Attributes.MAX_HEALTH && value == 1024 && getAttributeBaseValue(attribute) == HEALTH) {
            return HEALTH;
        }
        return value;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server) || !isAlive() || isNoAi()
                || !(getTarget() instanceof Player player) || !canAttack(player)) return;
        if (initialDelay > 0 && --initialDelay > 0) return;
        double start = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < MIMIC_COUNT; i++) {
            if (mimics[i] != null && mimics[i].isAlive() && mimics[i].level() == server) {
                if (mimics[i].getTarget() != player) {
                    mimics[i].setTarget(player);
                }
                continue;
            }
            mimics[i] = null;
            if (tickCount < retryAt[i]) continue;
            double angle = start + i * Math.PI * 2 / MIMIC_COUNT;
            for (int attempt = 0; attempt < 3; attempt++) {
                double radius = 6 + random.nextDouble() * 4;
                Vec3 spot = findSpace(server, player.position().add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
                if (spot == null) continue;
                K1ngMimicEntity mimic = new K1ngMimicEntity(ModEntities.K1NG_MIMIC.get(), server);
                mimic.moveTo(spot.x, spot.y, spot.z, (float) Math.toDegrees(angle) + 90, 0);
                mimic.pursue(this, player);
                if (server.addFreshEntity(mimic)) {
                    mimics[i] = mimic;
                }
                break;
            }
            // Only throttle failed placements in cramped terrain.
            if (mimics[i] == null) {
                retryAt[i] = tickCount + 10;
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (level() instanceof ServerLevel server && isAlive() && source.getEntity() instanceof Player player) {
            retreat(server, player);
        }
        return true;
    }

    private void retreat(ServerLevel server, Player player) {
        Vec3 origin = position();
        double away = Math.atan2(getZ() - player.getZ(), getX() - player.getX());
        for (int i = 0; i < 24; i++) {
            double angle = away + (random.nextDouble() - 0.5) * Math.PI;
            double distance = 5 + random.nextDouble() * 5;
            Vec3 spot = findSpace(server, origin.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
            if (spot == null || spot.distanceToSqr(player.position()) <= distanceToSqr(player)) continue;
            getNavigation().stop();
            teleportTo(spot.x, spot.y, spot.z);
            sparkCloud(server, origin);
            return;
        }
    }

    // Both entities share the same dimensions. Search nearby floors without loading chunks.
    private Vec3 findSpace(ServerLevel server, Vec3 candidate) {
        BlockPos top = BlockPos.containing(candidate).above(3);
        if (!server.hasChunkAt(top)) return null;
        for (int down = 0; down <= 6; down++) {
            BlockPos feet = top.below(down);
            if (!server.getBlockState(feet.below()).entityCanStandOn(server, feet.below(), this)) continue;
            Vec3 spot = Vec3.atBottomCenterOf(feet);
            AABB box = getBoundingBox().move(spot.subtract(position()));
            if (server.getWorldBorder().isWithinBounds(box) && server.noCollision(this, box)
                    && !server.containsAnyLiquid(box) && server.getEntities(this, box, e -> e.isAlive() && !e.isSpectator()).isEmpty()) {
                return spot;
            }
        }
        return null;
    }

    static void sparkCloud(ServerLevel server, Vec3 feet) {
        server.sendParticles(ModParticles.SPARKING.get(), feet.x, feet.y + 4, feet.z, 100, 1.1, 2, 1.1, 0.12);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        this.goalSelector.addGoal(2, new GroundPatrolGoal(this, 0.8));

        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 5, false, false, null));
    }
}

