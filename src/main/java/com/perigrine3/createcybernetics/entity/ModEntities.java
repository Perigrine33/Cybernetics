package com.perigrine3.createcybernetics.entity;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.entity.custom.*;
import com.perigrine3.createcybernetics.entity.projectile.EmpGrenadeProjectile;
import com.perigrine3.createcybernetics.entity.projectile.MacroprogramArrow;
import com.perigrine3.createcybernetics.entity.projectile.NuggetProjectile;
import com.perigrine3.createcybernetics.entity.projectile.SpdrWebProjectile;
import com.perigrine3.createcybernetics.entity.projectile.ZbmbTnt;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, CreateCybernetics.MODID);

    public static final Supplier<EntityType<InternalOrgansEntity>> INTERNAL_ORGANS =
            ENTITY_TYPES.register("internal_organs", () -> EntityType.Builder.of(InternalOrgansEntity::new, MobCategory.MISC)
                    .sized(0f, 0f).noSave().noSummon().build("internal_organs"));
    public static final Supplier<EntityType<GuardianBeamEntity>> GUARDIAN_BEAM =
            ENTITY_TYPES.register("guardian_beam", () -> EntityType.Builder.<GuardianBeamEntity>of(GuardianBeamEntity::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).clientTrackingRange(64).updateInterval(1).build("guardian_beam"));
    public static final DeferredHolder<EntityType<?>, EntityType<ArcLightningBoltEntity>> ARC_LIGHTNING_BOLT =
            ENTITY_TYPES.register("arc_lightning_bolt", () -> EntityType.Builder.<ArcLightningBoltEntity>of(ArcLightningBoltEntity::new, MobCategory.MISC)
                    .sized(0.0F, 0.0F).clientTrackingRange(96).updateInterval(1).noSave().noSummon().build("arc_lightning_bolt"));
    public static final Supplier<EntityType<NuggetProjectile>> NUGGET_PROJECTILE =
            ENTITY_TYPES.register("nugget_projectile", () -> EntityType.Builder.<NuggetProjectile>of(NuggetProjectile::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("nugget_projectile"));
    public static final Supplier<EntityType<EmpGrenadeProjectile>> EMP_GRENADE_PROJECTILE =
            ENTITY_TYPES.register("emp_grenade_projectile", () -> EntityType.Builder.<EmpGrenadeProjectile>of(EmpGrenadeProjectile::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f).clientTrackingRange(8).updateInterval(10).build("emp_grenade_projectile"));
    public static final Supplier<EntityType<MacroprogramArrow>> MACROPROGRAM_ARROW =
            ENTITY_TYPES.register("macroprogram_arrow", () -> EntityType.Builder.<MacroprogramArrow>of(MacroprogramArrow::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(20).build("macroprogram_arrow"));

    public static final DeferredHolder<EntityType<?>, EntityType<JackedInPlayerBodyEntity>> JACKED_IN_PLAYER_BODY =
            ENTITY_TYPES.register("jacked_in_player_body", () -> EntityType.Builder.of(JackedInPlayerBodyEntity::new, MobCategory.CREATURE).sized(0.6F, 1.8F).clientTrackingRange(10).updateInterval(2).build("jacked_in_player_body"));

    public static final DeferredHolder<EntityType<?>, EntityType<RipperEntity>> RIPPER =
            ENTITY_TYPES.register("ripper", () -> EntityType.Builder.of(RipperEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("ripper"));
    public static final DeferredHolder<EntityType<?>, EntityType<TatHogEntity>> TATHOG =
            ENTITY_TYPES.register("tathog", () -> EntityType.Builder.of(TatHogEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).updateInterval(3)
                    .build(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "tathog").toString()));

    public static final Supplier<EntityType<SmasherEntity>> SMASHER =
            ENTITY_TYPES.register("smasher", () -> EntityType.Builder.of(SmasherEntity::new, MobCategory.MONSTER)
                    .sized(1.1F, 2.5F).build("smasher"));
    public static final Supplier<EntityType<WyrmEntity>> WYRM =
            ENTITY_TYPES.register("wyrm", () -> EntityType.Builder.of(WyrmEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 1.0F).clientTrackingRange(12).updateInterval(1).build("wyrm"));
    public static final Supplier<EntityType<WthrEntity>> WTHR =
            ENTITY_TYPES.register("wthr", () -> EntityType.Builder.of(WthrEntity::new, MobCategory.MONSTER)
                    .sized(4.0F, 8.4F).eyeHeight(7.4F).clientTrackingRange(12).updateInterval(1).build("wthr"));
    public static final Supplier<EntityType<SrphmEntity>> SRPHM =
            ENTITY_TYPES.register("srphm", () -> EntityType.Builder.of(SrphmEntity::new, MobCategory.MONSTER)
                    .sized(2.0F, 4.6F).eyeHeight(3.6F).clientTrackingRange(12).updateInterval(3).build("srphm"));
    public static final Supplier<EntityType<SpdrEntity>> SPDR =
            ENTITY_TYPES.register("spdr", () -> EntityType.Builder.of(SpdrEntity::new, MobCategory.MONSTER)
                    .sized(3.0F, 4.5F).eyeHeight(3.4F).clientTrackingRange(12).updateInterval(3).build("spdr"));
    public static final Supplier<EntityType<ZbmbEntity>> ZBMB =
            ENTITY_TYPES.register("zbmb", () -> EntityType.Builder.of(ZbmbEntity::new, MobCategory.MONSTER)
                    .sized(2.4F, 4.6F).eyeHeight(3.9F).clientTrackingRange(12).updateInterval(3).build("zbmb"));
    public static final Supplier<EntityType<K1ngMimicEntity>> K1NG_MIMIC =
            ENTITY_TYPES.register("k1ng_mimic", () -> EntityType.Builder.of(K1ngMimicEntity::new, MobCategory.MISC)
                    .sized(2.6F, 8.0F).eyeHeight(6.2F).clientTrackingRange(12).updateInterval(3)
                    .noSave().noSummon().build("k1ng_mimic"));
    public static final Supplier<EntityType<S810Entity>> S810 =
            ENTITY_TYPES.register("s810", () -> EntityType.Builder.of(S810Entity::new, MobCategory.MONSTER)
                    .sized(4.5F, 3.3F).eyeHeight(2.5F).clientTrackingRange(12).updateInterval(1).build("s810"));
    public static final Supplier<EntityType<KrakenEntity>> KRAKEN =
            ENTITY_TYPES.register("kraken", () -> EntityType.Builder.of(KrakenEntity::new, MobCategory.MONSTER)
                    .sized(1.6F, 1.85F).eyeHeight(0.98F).clientTrackingRange(8).build("kraken"));

    public static final Supplier<EntityType<WispEntity>> WISP =
            ENTITY_TYPES.register("wisp", () -> EntityType.Builder.of(WispEntity::new, MobCategory.MONSTER)
                    .sized(0.4F, 0.8F).eyeHeight(0.52F).clientTrackingRange(8).build("wisp"));

    public static final Supplier<EntityType<DragonEntity>> DRAGON =
            ENTITY_TYPES.register("dragon", () -> EntityType.Builder.of(DragonEntity::new, MobCategory.MONSTER)
                    .sized(1.25F, 1.1F).eyeHeight(0.55F).fireImmune().clientTrackingRange(10).build("dragon"));

    public static final Supplier<EntityType<RavenEntity>> RAVEN =
            ENTITY_TYPES.register("raven", () -> EntityType.Builder.of(RavenEntity::new, MobCategory.MONSTER)
                    .sized(0.85F, 0.76F).eyeHeight(0.56F).clientTrackingRange(8).build("raven"));

    public static final Supplier<EntityType<ScorpionEntity>> SCORPION =
            ENTITY_TYPES.register("scorpion", () -> EntityType.Builder.of(ScorpionEntity::new, MobCategory.MONSTER)
                    .sized(0.7F, 0.6F).eyeHeight(0.26F).clientTrackingRange(8).build("scorpion"));

    public static final Supplier<EntityType<SkunkEntity>> SKUNK =
            ENTITY_TYPES.register("skunk", () -> EntityType.Builder.of(SkunkEntity::new, MobCategory.MONSTER)
                    .sized(0.55F, 0.65F).eyeHeight(0.38F).clientTrackingRange(8).build("skunk"));

    public static final Supplier<EntityType<HellhoundEntity>> HELLHOUND =
            ENTITY_TYPES.register("hellhound", () -> EntityType.Builder.of(HellhoundEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 0.85F).eyeHeight(0.68F).fireImmune().clientTrackingRange(8).build("hellhound"));
    public static final Supplier<EntityType<K1ngEntity>> K1NG =
            ENTITY_TYPES.register("k1ng", () -> EntityType.Builder.of(K1ngEntity::new, MobCategory.MONSTER)
                    .sized(2.6F, 8.0F).eyeHeight(6.2F).clientTrackingRange(12).updateInterval(3).build("k1ng"));
    public static final Supplier<EntityType<ZbmbTnt>> ZBMB_TNT =
            ENTITY_TYPES.register("zbmb_tnt", () -> EntityType.Builder.of(ZbmbTnt::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F).clientTrackingRange(8).updateInterval(1).noSummon().noSave().build("zbmb_tnt"));
    public static final Supplier<EntityType<SpdrWebProjectile>> SPDR_WEB =
            ENTITY_TYPES.register("spdr_web", () -> EntityType.Builder.of(SpdrWebProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(8).updateInterval(1).noSummon().build("spdr_web"));
    public static final Supplier<EntityType<CyberzombieEntity>> CYBERZOMBIE =
            ENTITY_TYPES.register("cyberzombie", () -> EntityType.Builder.of(CyberzombieEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).build("cyberzombie"));
    public static final Supplier<EntityType<CyberskeletonEntity>> CYBERSKELETON =
            ENTITY_TYPES.register("cyberskeleton", () -> EntityType.Builder.of(CyberskeletonEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.8F).build("cyberskeleton"));

    public static final Supplier<EntityType<CyberpillagerEntity>> CYBERPILLAGER =
            ENTITY_TYPES.register("cyberpillager", () -> EntityType.Builder.of(CyberpillagerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).build("cyberpillager"));

    public static final Supplier<EntityType<TechnomancerEntity>> TECHNOMANCER =
            ENTITY_TYPES.register("technomancer", () -> EntityType.Builder.of(TechnomancerEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).build("technomancer"));

    public static final Supplier<EntityType<HogBoyEntity>> HOGBOY =
            ENTITY_TYPES.register("hogboy", () -> EntityType.Builder.of(HogBoyEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("hogboy"));
    public static final Supplier<EntityType<PunklinEntity>> PUNKLIN =
            ENTITY_TYPES.register("punklin", () -> EntityType.Builder.of(PunklinEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("punklin"));
    public static final Supplier<EntityType<PigstromEntity>> PIGSTROM =
            ENTITY_TYPES.register("pigstrom", () -> EntityType.Builder.of(PigstromEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).build("pigstrom"));

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }
}
