package com.perigrine3.createcybernetics.event;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.client.RipperModel;
import com.perigrine3.createcybernetics.entity.client.models.CyberpillagerModel;
import com.perigrine3.createcybernetics.entity.client.models.TechnomancerModel;
import com.perigrine3.createcybernetics.entity.client.models.CyberskeletonModel;
import com.perigrine3.createcybernetics.entity.client.models.CyberzombieModel;
import com.perigrine3.createcybernetics.entity.client.models.HogBoyModel;
import com.perigrine3.createcybernetics.entity.client.models.InternalOrgans;
import com.perigrine3.createcybernetics.entity.client.models.PigstromModel;
import com.perigrine3.createcybernetics.entity.client.models.PunklinModel;
import com.perigrine3.createcybernetics.entity.client.models.SmasherModel;
import com.perigrine3.createcybernetics.entity.client.models.WyrmModel;
import com.perigrine3.createcybernetics.entity.client.models.DragonModel;
import com.perigrine3.createcybernetics.entity.client.models.SpdrModel;
import com.perigrine3.createcybernetics.entity.client.models.ZbmbModel;
import com.perigrine3.createcybernetics.entity.client.models.S810Model;
import com.perigrine3.createcybernetics.entity.client.models.HellhoundModel;
import com.perigrine3.createcybernetics.entity.client.models.SkunkModel;
import com.perigrine3.createcybernetics.entity.client.models.ScorpionModel;
import com.perigrine3.createcybernetics.entity.client.models.RavenModel;
import com.perigrine3.createcybernetics.entity.client.models.KrakenModel;
import com.perigrine3.createcybernetics.entity.client.models.K1ngModel;
import com.perigrine3.createcybernetics.entity.client.models.SrphmModel;
import com.perigrine3.createcybernetics.entity.client.models.WthrModel;
import com.perigrine3.createcybernetics.entity.custom.*;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.MOD)
public class ModEventBusEvents {
    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RipperModel.LAYER_LOCATION, RipperModel::createBodyLayer);
        event.registerLayerDefinition(InternalOrgans.LAYER_LOCATION, InternalOrgans::createBodyLayer);

        event.registerLayerDefinition(SmasherModel.LAYER_LOCATION, SmasherModel::createBodyLayer);
        event.registerLayerDefinition(WyrmModel.LAYER_LOCATION, WyrmModel::createBodyLayer);
        event.registerLayerDefinition(DragonModel.LAYER_LOCATION, DragonModel::createBodyLayer);
        event.registerLayerDefinition(WthrModel.LAYER_LOCATION, WthrModel::createBodyLayer);
        event.registerLayerDefinition(SrphmModel.LAYER_LOCATION, SrphmModel::createBodyLayer);
        event.registerLayerDefinition(SpdrModel.LAYER_LOCATION, SpdrModel::createBodyLayer);
        event.registerLayerDefinition(ZbmbModel.LAYER_LOCATION, ZbmbModel::createBodyLayer);
        event.registerLayerDefinition(S810Model.LAYER_LOCATION, S810Model::createBodyLayer);
        event.registerLayerDefinition(HellhoundModel.LAYER_LOCATION, HellhoundModel::createBodyLayer);
        event.registerLayerDefinition(SkunkModel.LAYER_LOCATION, SkunkModel::createBodyLayer);
        event.registerLayerDefinition(ScorpionModel.LAYER_LOCATION, ScorpionModel::createBodyLayer);
        event.registerLayerDefinition(RavenModel.LAYER_LOCATION, RavenModel::createBodyLayer);
        event.registerLayerDefinition(KrakenModel.LAYER_LOCATION, KrakenModel::createBodyLayer);
        event.registerLayerDefinition(K1ngModel.LAYER_LOCATION, K1ngModel::createBodyLayer);
        event.registerLayerDefinition(CyberzombieModel.LAYER_LOCATION, CyberzombieModel::createBodyLayer);
        event.registerLayerDefinition(CyberskeletonModel.LAYER_LOCATION, CyberskeletonModel::createBodyLayer);
        event.registerLayerDefinition(CyberpillagerModel.LAYER_LOCATION, CyberpillagerModel::createBodyLayer);
        event.registerLayerDefinition(TechnomancerModel.LAYER_LOCATION, TechnomancerModel::createBodyLayer);

        event.registerLayerDefinition(HogBoyModel.LAYER_LOCATION, HogBoyModel::createBodyLayer);
        event.registerLayerDefinition(PunklinModel.LAYER_LOCATION, PunklinModel::createBodyLayer);
        event.registerLayerDefinition(PigstromModel.LAYER_LOCATION, PigstromModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RIPPER.get(), RipperEntity.createAttributes().build());
        event.put(ModEntities.TATHOG.get(), TatHogEntity.createAttributes().build());

        event.put(ModEntities.SMASHER.get(), SmasherEntity.createAttributes().build());
        event.put(ModEntities.WYRM.get(), WyrmEntity.createAttributes().build());
        event.put(ModEntities.DRAGON.get(), DragonEntity.createAttributes().build());
        event.put(ModEntities.WTHR.get(), WthrEntity.createAttributes().build());
        event.put(ModEntities.SRPHM.get(), SrphmEntity.createAttributes().build());
        event.put(ModEntities.SPDR.get(), SpdrEntity.createAttributes().build());
        event.put(ModEntities.ZBMB.get(), ZbmbEntity.createAttributes().build());
        event.put(ModEntities.S810.get(), S810Entity.createAttributes().build());
        event.put(ModEntities.HELLHOUND.get(), HellhoundEntity.createAttributes().build());
        event.put(ModEntities.SKUNK.get(), SkunkEntity.createAttributes().build());
        event.put(ModEntities.WISP.get(), WispEntity.createAttributes().build());
        event.put(ModEntities.SCORPION.get(), ScorpionEntity.createAttributes().build());
        event.put(ModEntities.RAVEN.get(), RavenEntity.createAttributes().build());
        event.put(ModEntities.KRAKEN.get(), KrakenEntity.createAttributes().build());
        event.put(ModEntities.K1NG.get(), K1ngEntity.createAttributes().build());
        event.put(ModEntities.K1NG_MIMIC.get(), K1ngEntity.createAttributes().build());
        event.put(ModEntities.CYBERZOMBIE.get(), CyberzombieEntity.createAttributes().build());
        event.put(ModEntities.CYBERSKELETON.get(), CyberskeletonEntity.createAttributes().build());
        event.put(ModEntities.CYBERPILLAGER.get(), CyberpillagerEntity.createAttributes().build());
        event.put(ModEntities.TECHNOMANCER.get(), TechnomancerEntity.createAttributes().build());

        event.put(ModEntities.HOGBOY.get(), HogBoyEntity.createAttributes().build());
        event.put(ModEntities.PUNKLIN.get(), PunklinEntity.createAttributes().build());
        event.put(ModEntities.PIGSTROM.get(), PigstromEntity.createAttributes().build());
    }

    @SubscribeEvent
    public static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(ModEntities.CYBERPILLAGER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                PatrollingMonster::checkPatrollingMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.TECHNOMANCER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                PatrollingMonster::checkPatrollingMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.SMASHER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.CYBERZOMBIE.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.CYBERSKELETON.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);

        event.register(ModEntities.HOGBOY.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbstractCyberPiglinGangEntity::checkCyberPiglinSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.PUNKLIN.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbstractCyberPiglinGangEntity::checkCyberPiglinSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(ModEntities.PIGSTROM.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbstractCyberPiglinGangEntity::checkCyberPiglinSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    @SubscribeEvent
    public static void modifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        //event.modify(Items.WHEAT, builder -> builder
        //.set(DataComponents.FOOD, new FoodProperties.Builder().nutrition(4).saturationModifier(0.1F).build()));
    }
}
