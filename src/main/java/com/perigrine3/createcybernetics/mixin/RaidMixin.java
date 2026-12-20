package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.perigrine3.createcybernetics.ConfigValues;

import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.custom.SmasherEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Raid.class)
public abstract class RaidMixin {

    @Shadow @Final private net.minecraft.server.level.ServerLevel level;

    @Unique
    private boolean createcybernetics$spawnedSmasher = false;

    @WrapOperation(method = "spawnGroup", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"))
    private Entity createcybernetics$replaceRaidPillager(EntityType<?> type, Level level, Operation<Entity> original) {
        Raid raid = (Raid) (Object) this;
        if (type == EntityType.PILLAGER
                && raid.getGroupsSpawned() + 1 >= ConfigValues.CYBERPILLAGER_RAID_MIN_WAVE
                && ConfigValues.CYBERPILLAGER_RAID_CHANCE > 0.0D
                && level.getRandom().nextDouble() < ConfigValues.CYBERPILLAGER_RAID_CHANCE) {
            return original.call(ModEntities.CYBERPILLAGER.get(), level);
        }
        return original.call(type, level);
    }

    @Inject(method = "spawnGroup", at = @At("TAIL"))
    private void createcybernetics$maybeSpawnSmasher(BlockPos pos, CallbackInfo ci) {
        Raid raid = (Raid) (Object) this;
        int wave = raid.getGroupsSpawned();
        if (raid.getAllRaiders().stream().anyMatch(mob -> mob.getWave() == wave
                && mob.getType() == ModEntities.CYBERPILLAGER.get())) {
            int count = 1 + level.random.nextInt(3);
            for (int i = 0; i < count; i++) {
                var support = ModEntities.TECHNOMANCER.get().create(level);
                if (support != null) raid.joinRaid(wave, support, pos, false);
            }
        }

        if (createcybernetics$spawnedSmasher) return;
        if (wave < 3) return;

        int omenLevel = raid.getRaidOmenLevel();

        float chance = createcybernetics$computeSmasherChance(level.getDifficulty(), omenLevel, wave);
        if (chance <= 0.0f) return;
        if (level.getRandom().nextFloat() >= chance) return;

        SmasherEntity smasher = ModEntities.SMASHER.get().create(level);
        if (smasher == null) return;

        smasher.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);

        smasher.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        level.addFreshEntity(smasher);

        raid.addWaveMob(wave, smasher, true);

        createcybernetics$spawnedSmasher = true;
    }

    @Unique
    private static float createcybernetics$computeSmasherChance(Difficulty difficulty, int omenLevel, int wave) {
        float chance = 0.08f;

        chance += 0.10f * (wave - 2);
        chance += 0.07f * (omenLevel - 1);
        chance += switch (difficulty) {
            case PEACEFUL -> -1.0f;
            case EASY -> -0.01f;
            case NORMAL -> 0.00f;
            case HARD -> 0.5f;
        };

        return Mth.clamp(chance, 0.0f, 0.85f);
    }
}
