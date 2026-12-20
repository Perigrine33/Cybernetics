package com.perigrine3.createcybernetics.common.quickhack;

import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.EntityCyberwareData;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityManager;
import com.perigrine3.createcybernetics.common.quickhack.target.QuickhackTargets;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.entity.custom.CyberpillagerEntity;
import com.perigrine3.createcybernetics.entity.custom.SmasherEntity;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.cyberware.brain.CyberdeckItem;
import com.perigrine3.createcybernetics.item.cyberware.brain.ICEProtocolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

@EventBusSubscriber(modid = CreateCybernetics.MODID)
public final class CybermobQuickhacks {
    private static final String NEXT_CAST_TAG = "cc_next_cybermob_quickhack";
    private static final int CHECK_INTERVAL = 10;
    private static final List<Preset> PRESETS = List.of(
            new Preset("Optic Malfunction", MicroprogramRegistry.CYBEROPTICS, MicroprogramRegistry.MALFUNCTION),
            new Preset("Cyberdeck Reboot", MicroprogramRegistry.CYBERDECK, MicroprogramRegistry.REBOOT),
            new Preset("Power Drain", MicroprogramRegistry.POWER_SYSTEM, MicroprogramRegistry.DRAIN),
            new Preset("Motor Reboot", MicroprogramRegistry.MOTOR_CONTROL, MicroprogramRegistry.REBOOT)
    );

    private static final List<Preset> SPECIALISTS = List.of(
            new Preset("Motor Desync", MicroprogramRegistry.LEGS, MicroprogramRegistry.DESYNC),
            new Preset("Neural Reboot", MicroprogramRegistry.NEURAL_SYSTEM, MicroprogramRegistry.REBOOT),
            new Preset("System Malfunction", MicroprogramRegistry.ACTIVE_CYBERWARE, MicroprogramRegistry.MALFUNCTION)
    );
    private static final List<MicroprogramDefinition> PURGE = List.of(MicroprogramRegistry.SYSTEM_ALL, MicroprogramRegistry.PURGE);

    private CybermobQuickhacks() {}

    public static void rollShards(LivingEntity entity, EntityCyberwareData data, RandomSource random) {
        if (!hasWorkingDeck(entity, data)) return;

        rollPrograms(entity instanceof TechnomancerEntity, random, (name, nodes) -> addShard(data, name, nodes));
        entity.getPersistentData().putLong(NEXT_CAST_TAG, entity.level().getGameTime() + 20 + random.nextInt(41));
    }

    static void rollPrograms(boolean specialist, RandomSource random, BiConsumer<String, List<MicroprogramDefinition>> output) {
        List<Preset> available = new ArrayList<>(PRESETS);
        int count = specialist ? PlayerCyberwareData.CYBERDECK_QUICKHACK_SLOT_COUNT - 1 : 1 + random.nextInt(3);
        if (specialist) {
            Preset extra = SPECIALISTS.get(random.nextInt(SPECIALISTS.size()));
            output.accept(extra.name(), List.of(extra.target(), extra.function(), MicroprogramRegistry.DURATION_PLUS_PLUS));
            if (random.nextBoolean()) {
                output.accept("System Purge", PURGE);
                count--;
            }
        }
        for (int i = 0; i < count; i++) {
            Preset preset = available.remove(random.nextInt(available.size()));
            output.accept(preset.name(), specialist
                    ? List.of(preset.target(), preset.function(), MicroprogramRegistry.DURATION_PLUS)
                    : List.of(preset.target(), preset.function()));
        }
    }

    private static void addShard(EntityCyberwareData data, String name, List<MicroprogramDefinition> nodes) {
        ItemStack shard = new ItemStack(ModItems.QUICKHACK_SHARD.get());
        QuickhackProgramData.setProgram(shard, name, nodes);
        data.addQuickhackShard(shard);
    }

    private static boolean tryPurge(TechnomancerEntity caster) {
        var data = caster.getExistingDataOrNull(ModMobAttachments.CYBERENTITY_CYBERWARE);
        long now = caster.level().getGameTime();
        if (data == null || now < caster.getPersistentData().getLong(NEXT_CAST_TAG)
                || caster.hasEffect(ModEffects.EMP) || !hasWorkingDeck(caster, data)) return false;
        for (ItemStack shard : data.getQuickhackShards()) {
            if (!PURGE.equals(QuickhackProgramData.getNodes(shard))) continue;
            double range = CyberdeckItem.QUICKHACK_RANGE;
            for (Mob ally : caster.level().getEntitiesOfClass(Mob.class, caster.getBoundingBox().inflate(range),
                    mob -> (mob instanceof CyberpillagerEntity || mob instanceof SmasherEntity)
                            && mob.isAlive() && caster.distanceToSqr(mob) <= range * range
                            && QuickhackRuntimeManager.hasActiveQuickhack(mob))) {
                if (!caster.getSensing().hasLineOfSight(ally)) continue;
                var context = QuickhackExecutionContext.create(caster, ally, shard);
                if (context == null || !QuickhackExecutor.execute(context).success()) continue;
                caster.getPersistentData().putLong(NEXT_CAST_TAG, now + CyberdeckItem.QUICKHACK_COOLDOWN_TICKS);
                caster.showCast();
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onMobTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide() || !mob.isAlive() || mob.isNoAi()) return;
        if (mob instanceof TechnomancerEntity tech && tech.inCyberspace()) return;
        if ((mob.tickCount + mob.getId()) % CHECK_INTERVAL != 0) return;
        if (mob.hasEffect(ModEffects.SYNAPSE_BURNOUT)) return;
        if (mob instanceof TechnomancerEntity caster && tryPurge(caster)) return;
        if (!(mob.getTarget() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()
                || !mob.canAttack(player)) return;
        if (IceModule.hiddenFrom(mob, player)) return;
        if (mob.isWithinMeleeAttackRange(player) && !(mob instanceof TechnomancerEntity)) return;
        double range = CyberdeckItem.QUICKHACK_RANGE;
        if (mob.distanceToSqr(player) > range * range) return;

        var data = mob.getExistingDataOrNull(ModMobAttachments.CYBERENTITY_CYBERWARE);
        if (data == null) return;
        var shards = data.getQuickhackShards();
        if (shards.isEmpty()) return;

        long now = mob.level().getGameTime();
        if (now < mob.getPersistentData().getLong(NEXT_CAST_TAG) || mob.hasEffect(ModEffects.EMP)
                || !hasWorkingDeck(mob, data) || !mob.getSensing().hasLineOfSight(player)) return;

        List<QuickhackExecutionContext> viable = new ArrayList<>(shards.size());
        for (ItemStack shard : shards) {
            var context = QuickhackExecutionContext.create(mob, player, shard);
            if (context != null && hasApplicablePreset(context)) viable.add(context);
        }
        if (viable.isEmpty()) return;

        QuickhackExecutionContext context = viable.get(mob.getRandom().nextInt(viable.size()));
        mob.getPersistentData().putLong(NEXT_CAST_TAG, now + CyberdeckItem.QUICKHACK_COOLDOWN_TICKS);
        if (mob instanceof TechnomancerEntity caster) caster.showCast();
        Component name = Component.literal(context.programName() + ".exe");

        if (ICEProtocolItem.negatesQuickhack(context)) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.quickhack.target.ice_blocked", name)
                    .withStyle(ChatFormatting.DARK_GREEN), true);
            return;
        }

        QuickhackExecutionResult result = QuickhackExecutor.execute(context);
        if (result.success() && result.notifyTarget()) {
            player.displayClientMessage(Component.translatable("message.createcybernetics.quickhack.target.success", name)
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
        }
    }

    public static boolean hasWorkingDeck(LivingEntity entity, EntityCyberwareData data) {
        var brain = data.getAll().get(CyberwareSlot.BRAIN);
        if (brain == null) return false;

        for (int index = 0; index < brain.length; index++) {
            var implant = brain[index];
            if (implant == null || !(implant.getItem().getItem() instanceof CyberdeckItem)) continue;
            if (implant.isPowered() && data.isEnabled(CyberwareSlot.BRAIN, index)
                    && CyberwareDurabilityManager.isFunctional(entity, implant)
                    && !QuickhackRuntimeManager.isForcedPowerOff(entity, CyberwareSlot.BRAIN, index)) return true;
        }
        return false;
    }

    private static boolean hasApplicablePreset(QuickhackExecutionContext context) {
        var nodes = QuickhackProgramData.getNodes(context.quickhack());
        if (context.caster() instanceof TechnomancerEntity && nodes.size() == 3) {
            var target = QuickhackTargets.get(nodes.getFirst().id());
            return target != null && !target.resolve(context).isEmpty();
        }
        if (nodes.size() != 2) return false;

        for (Preset preset : PRESETS) {
            if (preset.target().equals(nodes.get(0)) && preset.function().equals(nodes.get(1))) {
                return !QuickhackTargets.get(preset.target().id()).resolve(context).isEmpty();
            }
        }
        return false;
    }

    private record Preset(String name, MicroprogramDefinition target, MicroprogramDefinition function) {}
}
