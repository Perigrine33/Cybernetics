package com.perigrine3.createcybernetics.event.custom;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.entity.custom.WthrEntity;
import com.perigrine3.createcybernetics.item.macroprogram.MaterializedDDoSItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class DDoSProjectileHitEvent {
    private static final int DDOS_DURATION_TICKS = 15 * 20;
    private static final int SLOWNESS_AMPLIFIER = 5;

    private DDoSProjectileHitEvent() {}

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();

        if (projectile.level().isClientSide) return;
        if (!projectile.getPersistentData().getBoolean(MaterializedDDoSItem.DDOS_PROJECTILE_FLAG)) return;
        if (!(event.getRayTraceResult() instanceof EntityHitResult hitResult)) return;
        if (!(hitResult.getEntity() instanceof LivingEntity target)) return;

        boolean fromHunter = projectile.getOwner() instanceof TechnomancerEntity;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, fromHunter ? 80 : DDOS_DURATION_TICKS,
                fromHunter ? 2 : SLOWNESS_AMPLIFIER, false, true, true));
        if (target instanceof WthrEntity wthr) {
            wthr.suppressLaser(DDOS_DURATION_TICKS);
        }
    }
}
