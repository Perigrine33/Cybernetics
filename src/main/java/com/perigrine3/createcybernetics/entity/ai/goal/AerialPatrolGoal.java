package com.perigrine3.createcybernetics.entity.ai.goal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.function.Consumer;

/**
 * Pick clear flight paths around the area where the mob last went idle.
 */
public class AerialPatrolGoal extends Goal {

    private final Mob mob;
    private final Consumer<Vec3> flyTo;
    private Vec3 home;
    private Vec3 waypoint;
    private int nextPick;

    public AerialPatrolGoal(Mob mob, double speed) {
        this(mob, point -> {
            Vec3 delta = point.subtract(mob.position());
            float yaw = (float) (Mth.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
            mob.setYRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            Vec3 motion = delta.normalize().scale(Math.min(speed, delta.length()));
            mob.setDeltaMovement(mob.getDeltaMovement().lerp(motion, 0.55));
        });
    }

    public AerialPatrolGoal(Mob mob, Consumer<Vec3> flyTo) {
        this.mob = mob;
        this.flyTo = flyTo;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() == null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        home = mob.position();
        nextPick = 0;
    }

    @Override
    public void tick() {
        if (waypoint != null && (mob.distanceToSqr(waypoint) < 1.5 || mob.horizontalCollision || mob.verticalCollision)) {
            waypoint = null;
            nextPick = 0;
        }
        if (mob.tickCount >= nextPick) {
            waypoint = chooseWaypoint();
            nextPick = mob.tickCount + (waypoint == null ? 10 : 60);
        }
        if (waypoint != null) {
            flyTo.accept(waypoint);
        } else mob.setDeltaMovement(mob.getDeltaMovement().scale(0.6));
    }

    private Vec3 chooseWaypoint() {
        var random = mob.getRandom();
        Vec3 start = mob.position();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = attempt < 6 ? 5 + random.nextDouble() * 5 : 3;
            Vec3 origin = attempt < 6 ? home : start;
            Vec3 point = origin.add(radius * Math.cos(angle), 0, radius * Math.sin(angle));
            if (point.distanceToSqr(home) > 144) continue;

            // Short fallback routes stay level so tall bosses can patrol under low ceilings.
            if (attempt < 6) {
                Vec3 probe = point.add(0, 0.5, 0);
                var floor = mob.level().clip(new ClipContext(probe, probe.add(0, -10, 0),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
                double y = floor.getType() == HitResult.Type.BLOCK
                        ? floor.getLocation().y + 1.3 + random.nextDouble() * 3
                        : home.y + random.nextDouble() * 2;
                point = new Vec3(point.x, y, point.z);
            }
            Vec3 delta = point.subtract(start);
            if (delta.lengthSqr() < 6.25) continue;
            int steps = (int) Math.ceil(delta.length());
            boolean clear = true;
            for (int step = 1; step <= steps; step++) {
                var box = mob.getBoundingBox().move(delta.scale((double) step / steps));
                if (!mob.level().noCollision(mob, box) || mob.level().containsAnyLiquid(box)) {
                    clear = false;
                    break;
                }
            }
            if (clear) return point;
        }
        return null;
    }

    @Override
    public void stop() {
        waypoint = null;
        mob.setDeltaMovement(Vec3.ZERO);
    }
}
