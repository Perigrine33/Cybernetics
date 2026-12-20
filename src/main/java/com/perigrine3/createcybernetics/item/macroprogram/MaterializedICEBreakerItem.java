package com.perigrine3.createcybernetics.item.macroprogram;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramExecutionManager;
import com.perigrine3.createcybernetics.common.macroprogram.MacroprogramRegistry;
import com.perigrine3.createcybernetics.entity.custom.CyberspaceBossEntity;
import com.perigrine3.createcybernetics.entity.custom.WyrmEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public class MaterializedICEBreakerItem extends Item {
    private static final int VULNERABILITY_TICKS = 15 * 20;
    private static final String VULNERABLE_UNTIL = "CreateCyberneticsIcebreakerVulnerableUntil";

    public MaterializedICEBreakerItem(Properties properties) {
        super(properties);
    }

    private static boolean isAI(Entity target) {
        return target instanceof CyberspaceBossEntity || target instanceof WyrmEntity;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void restrictTargets(AttackEntityEvent event) {
        if (event.getEntity().getMainHandItem().getItem() instanceof MaterializedICEBreakerItem
                && !isAI(event.getTarget())) {
            event.setCanceled(true);
        }
    }

    // Mantis Blades can enable sweeping even when the held item isn't a sword.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preventSweep(SweepAttackEvent event) {
        if (event.getEntity().getMainHandItem().getItem() instanceof MaterializedICEBreakerItem) {
            event.setSweeping(false);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        String program = MacroprogramRegistry.ICEBREAKER.id();
        if (!isAI(target)) return false;
        if (!(attacker instanceof ServerPlayer player)
                || !MacroprogramExecutionManager.isActive(player, program)) return true;

        target.getPersistentData().putLong(VULNERABLE_UNTIL, target.level().getGameTime() + VULNERABILITY_TICKS);
        player.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.5D,
                target.getZ(), 45, 0.45D, 0.65D, 0.45D, 0.15D);
        MacroprogramExecutionManager.endProgram(player, program, true);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void amplifyAttacks(LivingDamageEvent.Pre event) {
        LivingEntity target = event.getEntity();
        if (!isAI(target) || target.level().isClientSide()
                || !(event.getSource().getEntity() instanceof LivingEntity)) return;
        if (target.level().getGameTime() < target.getPersistentData().getLong(VULNERABLE_UNTIL)) {
            event.setNewDamage(event.getNewDamage() * 2.0F);
        }
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) {
        return false;
    }
}
