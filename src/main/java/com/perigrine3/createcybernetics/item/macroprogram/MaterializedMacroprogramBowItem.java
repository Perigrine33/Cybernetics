package com.perigrine3.createcybernetics.item.macroprogram;

import com.perigrine3.createcybernetics.entity.projectile.MacroprogramArrow;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public abstract class MaterializedMacroprogramBowItem extends BowItem {
    private final int projectileColor;

    protected MaterializedMacroprogramBowItem(Properties properties, int projectileColor) {
        super(properties);
        this.projectileColor = projectileColor;
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit) {
        MacroprogramArrow arrow = new MacroprogramArrow(level, shooter, weapon, ammo, projectileColor);
        arrow.setCritArrow(isCrit);
        return customArrow(arrow, ammo, weapon);
    }

    protected abstract void markProjectile(LivingEntity shooter, Projectile projectile);

    @Override
    protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index, float velocity,
                                   float inaccuracy, float angle, LivingEntity target) {
        super.shootProjectile(shooter, projectile, index, velocity, inaccuracy, angle, target);
        if (!shooter.level().isClientSide) markProjectile(shooter, projectile);
    }

    public void fireAt(ServerLevel level, LivingEntity shooter, LivingEntity target, Vec3 velocity) {
        ItemStack ammo = new ItemStack(Items.ARROW);
        ammo.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        Projectile shot = createProjectile(level, shooter, shooter.getMainHandItem(), ammo, false);
        markProjectile(shooter, shot);
        float speed = 2.1F;
        double flight = shooter.distanceTo(target) / speed;
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.55, 0)
                .add(velocity.scale(Math.min(8, flight))).subtract(shot.position());
        shot.shoot(aim.x, aim.y + 0.025 * flight * flight, aim.z, speed, 1.5F);
        level.addFreshEntity(shot);
        level.playSound(null, shooter.blockPosition(), SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 1.0F, 1.1F);
    }

    @Override
    public Predicate<ItemStack> getAllSupportedProjectiles() {
        return stack -> false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        InteractionResultHolder<ItemStack> result = EventHooks.onArrowNock(stack, level, player, hand, true);
        if (result != null) return result;

        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(entity instanceof Player player)) return;

        int charge = EventHooks.onArrowLoose(stack, level, player, getUseDuration(stack, entity) - timeLeft, true);
        if (charge < 0) return;

        float power = getPowerForTime(charge);
        if (power < 0.1F) return;

        if (level instanceof ServerLevel serverLevel) {
            int projectileCount = EnchantmentHelper.processProjectileCount(serverLevel, stack, player, 1);
            List<ItemStack> projectiles = new ArrayList<>(projectileCount);
            for (int i = 0; i < projectileCount; i++) {
                ItemStack projectile = new ItemStack(Items.ARROW);
                projectile.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
                projectiles.add(projectile);
            }
            if (!projectiles.isEmpty()) {
                shoot(serverLevel, player, player.getUsedItemHand(), stack, projectiles, power * 3.0F, 1.0F,
                        power == 1.0F, null);
            }
        }

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT,
                SoundSource.PLAYERS, 1.0F, 1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
        player.awardStat(Stats.ITEM_USED.get(this));
    }
}
