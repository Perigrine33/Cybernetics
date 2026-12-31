package com.perigrine3.createcybernetics.entity.ai.goal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;

public final class GroundPatrolGoal extends Goal {

    private final PathfinderMob mob;
    private final double speed;
    private final BooleanSupplier canPatrol;
    private Vec3 home;
    private int nextPick;

    public GroundPatrolGoal(PathfinderMob mob, double speed) {
        this(mob, speed, () -> true);
    }

    public GroundPatrolGoal(PathfinderMob mob, double speed, BooleanSupplier canPatrol) {
        this.mob = mob;
        this.speed = speed;
        this.canPatrol = canPatrol;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() == null && canPatrol.getAsBoolean();
    }

    @Override
    public void start() {
        home = mob.position();
        nextPick = 0;
    }

    @Override
    public void tick() {
        var navigation = mob.getNavigation();
        if (!navigation.isDone() || mob.tickCount < nextPick) return;
        nextPick = mob.tickCount + 10;
        // Prefer the current floor so darker spaces beneath it don't win every search.
        Vec3 point = LandRandomPos.getPos(mob, 9, 0, this::scoreWaypoint);
        if (point == null) {
            point = LandRandomPos.getPos(mob, 9, 3, this::scoreWaypoint);
        }
        if (point == null) return;
        var path = navigation.createPath(BlockPos.containing(point), 0);
        if (path != null && path.canReach()) {
            navigation.moveTo(path, speed);
        }
    }

    private double scoreWaypoint(BlockPos pos) {
        Vec3 point = Vec3.atBottomCenterOf(pos);
        if (point.distanceToSqr(home) > 12 * 12 || mob.distanceToSqr(point) < 3 * 3) {
            return Double.NEGATIVE_INFINITY;
        }
        return mob.getWalkTargetValue(pos);
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
    }
}
