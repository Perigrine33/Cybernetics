package com.perigrine3.createcybernetics.entity.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.client.models.HellhoundModel;
import com.perigrine3.createcybernetics.entity.client.models.K1ngModel;
import com.perigrine3.createcybernetics.entity.client.models.KrakenModel;
import com.perigrine3.createcybernetics.entity.client.models.RavenModel;
import com.perigrine3.createcybernetics.entity.client.models.S810Model;
import com.perigrine3.createcybernetics.entity.client.models.ScorpionModel;
import com.perigrine3.createcybernetics.entity.client.models.SkunkModel;
import com.perigrine3.createcybernetics.entity.client.models.SpdrModel;
import com.perigrine3.createcybernetics.entity.client.models.SrphmModel;
import com.perigrine3.createcybernetics.entity.client.models.WthrModel;
import com.perigrine3.createcybernetics.entity.client.models.ZbmbModel;
import com.perigrine3.createcybernetics.entity.custom.HellhoundEntity;
import com.perigrine3.createcybernetics.entity.custom.KrakenEntity;
import com.perigrine3.createcybernetics.entity.custom.RavenEntity;
import com.perigrine3.createcybernetics.entity.custom.S810Entity;
import com.perigrine3.createcybernetics.entity.custom.ScorpionEntity;
import com.perigrine3.createcybernetics.entity.custom.SkunkEntity;
import com.perigrine3.createcybernetics.entity.custom.SpdrEntity;
import com.perigrine3.createcybernetics.entity.custom.SrphmEntity;
import com.perigrine3.createcybernetics.entity.custom.WthrEntity;
import com.perigrine3.createcybernetics.entity.custom.ZbmbEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Monster;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

public final class CyberspaceBossRenderer<T extends Monster> extends MobRenderer<T, HierarchicalModel<T>> {

    private final ResourceLocation texture;
    private final Map<SpdrEntity, SurfacePose> surfacePoses = new WeakHashMap<>();

    private record SurfacePose(Quaternionf rotation, float age) {
    }

    private CyberspaceBossRenderer(EntityRendererProvider.Context context, HierarchicalModel<T> model,
                                   String textureName, float shadowRadius) {
        super(context, model, shadowRadius);
        texture = ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/" + textureName + ".png");
    }

    public static CyberspaceBossRenderer<S810Entity> s810(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new S810Model(context.bakeLayer(S810Model.LAYER_LOCATION)), "s810", 2.4F);
    }

    public static CyberspaceBossRenderer<HellhoundEntity> hellhound(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new HellhoundModel(context.bakeLayer(HellhoundModel.LAYER_LOCATION)), "hellhound", 0.45F);
    }

    public static CyberspaceBossRenderer<SkunkEntity> skunk(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new SkunkModel(context.bakeLayer(SkunkModel.LAYER_LOCATION)), "skunk", 0.35F);
    }

    public static CyberspaceBossRenderer<ScorpionEntity> scorpion(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new ScorpionModel(context.bakeLayer(ScorpionModel.LAYER_LOCATION)), "scorpion", 0.35F);
    }

    public static CyberspaceBossRenderer<RavenEntity> raven(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new RavenModel(context.bakeLayer(RavenModel.LAYER_LOCATION)), "raven", 0.42F);
    }

    public static CyberspaceBossRenderer<KrakenEntity> kraken(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new KrakenModel(context.bakeLayer(KrakenModel.LAYER_LOCATION)), "kraken", 0.85F);
    }

    public static CyberspaceBossRenderer<WthrEntity> wthr(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new WthrModel(context.bakeLayer(WthrModel.LAYER_LOCATION)), "wthr", 1.8F);
    }

    public static CyberspaceBossRenderer<SrphmEntity> srphm(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new SrphmModel(context.bakeLayer(SrphmModel.LAYER_LOCATION)), "srphim", 1.0F);
    }

    public static CyberspaceBossRenderer<SpdrEntity> spdr(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new SpdrModel(context.bakeLayer(SpdrModel.LAYER_LOCATION)), "spdr", 1.4F);
    }

    public static CyberspaceBossRenderer<ZbmbEntity> zbmb(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new ZbmbModel(context.bakeLayer(ZbmbModel.LAYER_LOCATION)), "zbmb", 1.4F);
    }

    public static <T extends Monster> CyberspaceBossRenderer<T> k1ng(EntityRendererProvider.Context context) {
        return new CyberspaceBossRenderer<>(context, new K1ngModel<T>(context.bakeLayer(K1ngModel.LAYER_LOCATION)), "k1ng", 1.6F);
    }

    @Override
    protected void scale(T entity, PoseStack pose, float partialTick) {
        super.scale(entity, pose, partialTick);
        if (entity instanceof S810Entity || entity instanceof WthrEntity || model instanceof K1ngModel<?>) {
            pose.scale(2, 2, 2);
        }
    }

    @Override
    protected void setupRotations(T entity, PoseStack pose, float age, float bodyYaw, float partialTick, float scale) {
        if (entity instanceof SpdrEntity spider && spider.isAlive()) {
            Direction normal = spider.getSurfaceNormal();
            Quaternionf target = normal == Direction.DOWN ? new Quaternionf().rotateZ((float) Math.PI)
                    : new Quaternionf().rotationTo(0, 1, 0, normal.getStepX(), normal.getStepY(), normal.getStepZ());
            SurfacePose previous = surfacePoses.get(spider);
            float elapsed = previous == null ? 0 : Math.max(0, age - previous.age());
            Quaternionf rotation = previous == null ? target
                    : previous.rotation().slerp(target, 1.0F - (float) Math.exp(-0.4F * elapsed));
            surfacePoses.put(spider, new SurfacePose(rotation, age));
            Vector3f up = rotation.transform(new Vector3f(0, 1, 0));
            float halfHeight = spider.getBbHeight() * 0.5F;
            float halfWidth = spider.getBbWidth() * 0.5F;
            float extent = Math.abs(up.y) * halfHeight + Math.max(Math.abs(up.x), Math.abs(up.z)) * halfWidth;
            pose.translate(up.x * (halfHeight - extent), halfHeight + up.y * (halfHeight - extent),
                    up.z * (halfHeight - extent));
            pose.mulPose(rotation);
            pose.translate(0, -halfHeight, 0);
            if (normal.getAxis().isHorizontal()) {
                bodyYaw = normal.getOpposite().toYRot();
            }
            if (normal == Direction.DOWN) {
                bodyYaw = -bodyYaw;
            }
        }
        super.setupRotations(entity, pose, age, bodyYaw, partialTick, scale);
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light) {
        var body = getRenderType(entity, true, false, false);
        super.render(entity, yaw, partialTick, pose, CyberspaceEnemyTint.apply(entity, texture, body, buffers), light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
