package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.perigrine3.createcybernetics.entity.ModEntities;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.structures.WoodlandMansionPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WoodlandMansionPieces.WoodlandMansionPiece.class)
public abstract class TechnomancerMansionMixin {
    @WrapOperation(method = "handleDataMarker", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"))
    private Entity createcybernetics$replaceWarrior(EntityType<?> type, Level level, Operation<Entity> original,
            String marker, net.minecraft.core.BlockPos pos, net.minecraft.world.level.ServerLevelAccessor world,
            net.minecraft.util.RandomSource random, net.minecraft.world.level.levelgen.structure.BoundingBox bounds) {
        if (type == EntityType.VINDICATOR && random.nextFloat() < 0.20F) {
            return original.call(ModEntities.TECHNOMANCER.get(), level);
        }
        return original.call(type, level);
    }
}
