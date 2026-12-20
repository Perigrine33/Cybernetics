package com.perigrine3.createcybernetics.entity.client.models;

import com.perigrine3.createcybernetics.entity.custom.CyberspaceBossEntity;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

final class BossLookPose {
    private static final double MODEL_Y_ORIGIN = 24.016;
    private final Map<CyberspaceBossEntity, Pose> poses = new WeakHashMap<>();

    static Vector3f targetDirection(CyberspaceBossEntity entity, float partialTick, double x, double y, double z) {
        Player player = entity.getLookPlayer();
        if (player == null) return null;

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        Vec3 world = player.getEyePosition(partialTick).subtract(entity.getPosition(partialTick));
        Vec3 local = world.yRot((bodyYaw - 180.0F) * Mth.DEG_TO_RAD).multiply(-16.0, -16.0, 16.0)
                .add(0, MODEL_Y_ORIGIN, 0).subtract(x, y, z);
        return local.lengthSqr() < 1.0E-6 ? null : local.normalize().toVector3f();
    }

    Quaternionf smooth(CyberspaceBossEntity entity, float age, Quaternionf goal) {
        Pose pose = poses.computeIfAbsent(entity, ignored -> new Pose(new Quaternionf(goal), age));
        float elapsed = Mth.clamp(age - pose.age, 0.0F, 5.0F);
        pose.age = age;
        pose.rotation.slerp(goal, 1.0F - (float) Math.exp(-0.3F * elapsed));
        return pose.rotation;
    }

    static void apply(ModelPart part, Quaternionf rotation) {
        Vector3f angles = rotation.getEulerAnglesZYX(new Vector3f());
        part.setRotation(angles.x, angles.y, angles.z);
    }

    private static final class Pose {
        private final Quaternionf rotation;
        private float age;

        private Pose(Quaternionf rotation, float age) {
            this.rotation = rotation;
            this.age = age;
        }
    }
}
