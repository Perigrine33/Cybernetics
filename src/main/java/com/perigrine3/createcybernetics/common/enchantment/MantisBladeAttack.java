package com.perigrine3.createcybernetics.common.enchantment;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class MantisBladeAttack {
    private record Weapon(Player player, ItemStack blade) {}

    private static final ThreadLocal<Weapon> ACTIVE = new ThreadLocal<>();

    private MantisBladeAttack() {}

    public static void withWeapon(Player player, ItemStack blade, Runnable attack) {
        Weapon previous = ACTIVE.get();
        if (blade.isEmpty()) ACTIVE.remove();
        else ACTIVE.set(new Weapon(player, blade));
        try {
            attack.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static ItemStack weapon(LivingEntity entity) {
        Weapon weapon = ACTIVE.get();
        return weapon != null && weapon.player() == entity ? weapon.blade() : ItemStack.EMPTY;
    }
}
