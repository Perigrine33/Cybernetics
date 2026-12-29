package com.perigrine3.createcybernetics.common.organs;

import com.perigrine3.createcybernetics.ConfigValues;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.CyberwareDurabilityCategory;
import com.perigrine3.createcybernetics.common.durability.CyberwareDurabilityManager;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.EntityCyberwareData;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.ModMobAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.cybereyes.CybereyeVisualConfig;
import com.perigrine3.createcybernetics.common.gamerules.ModGameRules;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.common.surgery.RobosurgeonSlotMap;
import com.perigrine3.createcybernetics.compat.corpse.CorpseCompat;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceTravelManager;
import com.perigrine3.createcybernetics.entity.ModEntities;
import com.perigrine3.createcybernetics.entity.custom.TechnomancerEntity;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.cyberware.arm.ArmCannonItem;
import com.perigrine3.createcybernetics.item.cyberware.bone.SpinalInjectorItem;
import com.perigrine3.createcybernetics.item.generic.XPCapsuleItem;
import com.perigrine3.createcybernetics.network.payload.CybereyeIrisSyncS2CPayload;
import com.perigrine3.createcybernetics.util.ModTags;
import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CyberwareDeathReset {

    private static final float MOB_CYBERWARE_DROP_CHANCE = 0.15f;
    private static final float HUMAN_FLESH_DROP_CHANCE = 0.15f;
    private static final float SMASHER_CYBERWARE_DROP_CHANCE = 0.75f;

    private static final float HOGBOY_CYBERWARE_DROP_CHANCE = 0.10f;
    private static final float PUNKLIN_CYBERWARE_DROP_CHANCE = 0.15f;
    private static final float PIGSTROM_CYBERWARE_DROP_CHANCE = 0.20f;

    private static final String KEY_LAST_DEATH_IMPLANT_CAUSED = "cc_last_death_implant_caused";

    private CyberwareDeathReset() {}

    public static boolean isImplantCaused(DamageSource source) {
        return source != null && source.is(ModTags.DamageTypes.IMPLANT_CAUSED);
    }

    public static boolean shouldKeepCyberware(ServerPlayer player, boolean implantCausedDeath) {
        if (ConfigValues.KEEP_CYBERWARE) return true;
        if (player == null || ModGameRules.RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH == null) return false;
        return player.serverLevel().getGameRules().getBoolean(ModGameRules.RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH)
                && !implantCausedDeath;
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;

        Player newPlayer = event.getEntity();
        if (newPlayer.level().isClientSide) return;

        Player original = event.getOriginal();

        copyCybereyeCfg(original, newPlayer);

        boolean implantCaused;
        if (original.getPersistentData().contains(KEY_LAST_DEATH_IMPLANT_CAUSED)) {
            implantCaused = original.getPersistentData().getBoolean(KEY_LAST_DEATH_IMPLANT_CAUSED);
            original.getPersistentData().remove(KEY_LAST_DEATH_IMPLANT_CAUSED);
        } else {
            implantCaused = isImplantCaused(original.getLastDamageSource());
        }
        newPlayer.getPersistentData().remove(KEY_LAST_DEATH_IMPLANT_CAUSED);

        PlayerCyberwareData newData = newPlayer.getData(ModAttachments.CYBERWARE);
        if (newData == null) return;

        boolean keepCyberware = newPlayer instanceof ServerPlayer sp
                ? shouldKeepCyberware(sp, implantCaused)
                : ConfigValues.KEEP_CYBERWARE || (ModGameRules.RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH != null
                        && newPlayer.level().getGameRules().getBoolean(ModGameRules.RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH)
                        && !implantCaused);

        if (keepCyberware) {
            PlayerCyberwareData oldData = original.getData(ModAttachments.CYBERWARE);
            if (oldData == null) return;

            HolderLookup.Provider provider = newPlayer.registryAccess();
            CompoundTag copied = oldData.serializeNBT(provider);
            newData.deserializeNBT(copied, provider);

            repopulateMissingDefaultOrgansAfterKeepCyberwareDeath(newData);
            restoreDefaultHeartIfUnpoweredCyberheartWouldSoftlock(newData);
            repairDefaultOrgans(newData);

            reapplyInstalledCyberwareHooks(newPlayer instanceof ServerPlayer sp ? sp : null, newData);

            newData.setDirty();
            if (newPlayer instanceof ServerPlayer sp) {
                ModAttachments.syncCyberware(sp);
            } else {
                newPlayer.syncData(ModAttachments.CYBERWARE);
            }
            return;
        }

        newData.resetToDefaultOrgans();
        newData.setDirty();
        if (newPlayer instanceof ServerPlayer sp) {
            ModAttachments.syncCyberware(sp);
        } else {
            newPlayer.syncData(ModAttachments.CYBERWARE);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (sp.level().isClientSide) return;

        ModAttachments.syncCyberware(sp);
        syncCybereyeCfgToClients(sp);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide) return;

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) return;

        if (!player.isFakePlayer() && !data.hasAnyInSlots(CyberwareSlot.BRAIN)) {
            data.resetToDefaultOrgans();
            data.setDirty();
        }

        player.syncData(ModAttachments.CYBERWARE);

        if (player instanceof ServerPlayer sp) {
            syncCybereyeCfgToClients(sp);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHumanFleshDrop(LivingDropsEvent event) {
        if (ModItems.HUMAN_FLESH == null) return;
        LivingEntity living = event.getEntity();
        if (!(living instanceof ServerPlayer || living instanceof Villager || living.getType().is(EntityTypeTags.ILLAGER))) return;
        if (living.level().isClientSide() || living.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)
                || !living.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        if (living instanceof TechnomancerEntity tech && !tech.canDropPhysicalItems()) return;
        if (living.getRandom().nextFloat() >= HUMAN_FLESH_DROP_CHANCE) return;

        ItemStack flesh = new ItemStack(ModItems.HUMAN_FLESH.get(), living.getRandom().nextIntBetweenInclusive(1, 3));
        ItemEntity drop = new ItemEntity(living.level(), living.getX(), living.getY(), living.getZ(), flesh);
        drop.setDefaultPickUpDelay();
        event.getDrops().add(drop);
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;

        LivingEntity living = event.getEntity();
        if (living.level().isClientSide) return;

        if (living instanceof ServerPlayer player) {
            if (player.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL) && CyberspaceTravelManager.hasReturnPoint(player)) {
                event.setCanceled(true);

                if (CyberspaceTravelManager.handleCyberspaceDeath(player)) {
                    return;
                }

                event.setCanceled(false);
            }

            boolean implantCaused = isImplantCaused(event.getSource());
            player.getPersistentData().putBoolean(KEY_LAST_DEATH_IMPLANT_CAUSED, implantCaused);
            handlePlayerDeath(player, implantCaused);
            return;
        }

        if (living instanceof TechnomancerEntity tech && !tech.canDropPhysicalItems()) return;

        if (dropsScavengedCyberware(living)) {
            dropInstalledCyberware(living, true);
            return;
        }

        if (dropsFreshCyberware(living)) {
            dropInstalledCyberware(living, false);
        }
    }

    private static void transferDestroyedImplants(ServerPlayer player, PlayerCyberwareData data) {
        List<InstalledCyberware> destroyed = new ArrayList<>();
        data.getAll().forEach((slot, implants) -> {
            for (InstalledCyberware installed : implants) {
                if (installed == null || !CyberwareDurabilityManager.isBroken(installed)) continue;
                ItemStack stack = installed.getItem();
                if (DefaultOrgans.isOrganForSlot(stack, slot)) continue;
                if (stack.getItem() instanceof ICyberwareItem item
                        && item.getDurabilityCategory(stack, slot) != CyberwareDurabilityCategory.DEFAULT_ORGAN) {
                    destroyed.add(installed);
                }
            }
        });
        if (destroyed.isEmpty()) return;

        List<ItemStack> drops = destroyed.stream().map(InstalledCyberware::getItem).map(ItemStack::copy).toList();
        boolean captured = CorpseCompat.captureDestroyedImplants(player, drops);
        for (InstalledCyberware installed : destroyed) {
            data.remove(installed.getSlot(), installed.getIndex());
            ItemStack stack = installed.getItem();
            ((ICyberwareItem) stack.getItem()).onRemoved(player, stack);
        }
        data.setDirty();
        if (captured) {
            CorpseCompat.syncPendingCorpseVisualSnapshotOnDeath(player);
        } else {
            drops.forEach(player::spawnAtLocation);
        }
    }

    private static void handlePlayerDeath(ServerPlayer player, boolean implantCaused) {
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (shouldKeepCyberware(player, implantCaused)) {
            transferDestroyedImplants(player, data);
            return;
        }

        if (CorpseCompat.capturePlayerDeathForCorpse(player)) {
            CorpseCompat.syncPendingCorpseVisualSnapshotOnDeath(player);
            return;
        }

        boolean hadCorticalStack = hasCorticalStackInstalled(player);
        int xpPoints = hadCorticalStack ? getTotalXpPoints(player) : 0;
        boolean capsuleDropped = false;

        HolderLookup.Provider provider = player.registryAccess();

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            int mappedSize = RobosurgeonSlotMap.mappedSize(slot);

            for (int i = 0; i < mappedSize; i++) {
                InstalledCyberware installed = data.get(slot, i);
                ItemStack installedStack = (installed != null && installed.getItem() != null)
                        ? installed.getItem()
                        : ItemStack.EMPTY;

                ItemStack def = DefaultOrgans.get(slot, i);
                if (def == null) def = ItemStack.EMPTY;

                ItemStack effective = !installedStack.isEmpty() ? installedStack : def;
                if (effective.isEmpty()) continue;

                if (ModItems.BRAINUPGRADES_CORTICALSTACK != null
                        && effective.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                    if (hadCorticalStack && !capsuleDropped) {
                        String ownerName = player.getGameProfile().getName();
                        ItemStack capsule = XPCapsuleItem.makeCapsule(ownerName, xpPoints);
                        player.spawnAtLocation(capsule);
                        capsuleDropped = true;
                    }

                    if (!shouldDropInstalledOnDeath(effective, slot)) continue;

                    ItemStack drop = sanitizeStoredInventoryNbtForDeathDrop(effective, provider);
                    player.spawnAtLocation(drop);
                    continue;
                }

                if (shouldDropInstalledOnDeath(effective, slot)) {
                    ItemStack drop = sanitizeStoredInventoryNbtForDeathDrop(effective, provider);
                    player.spawnAtLocation(drop);
                }
            }
        }

        dropChipwareShards(player, data);
        dropCyberdeckShards(player, data);
        dropSpinalInjectorInventory(player, data);
        dropArmCannonInventory(player, data);
        dropHeatEngineInventory(player, data);
        dropFaceplateMaskInventory(player, data);

        clearTransferredStoredInventories(data);
        data.setDirty();
        player.syncData(ModAttachments.CYBERWARE);
    }

    private static boolean dropsScavengedCyberware(LivingEntity entity) {
        return entity.getType() == ModEntities.CYBERZOMBIE.get()
                || entity.getType() == ModEntities.CYBERSKELETON.get();
    }

    private static boolean dropsFreshCyberware(LivingEntity entity) {
        return entity.getType() == ModEntities.SMASHER.get() ||
                entity.getType() == ModEntities.CYBERPILLAGER.get() ||
                entity.getType() == ModEntities.TECHNOMANCER.get() ||
                entity.getType() == ModEntities.HOGBOY.get() ||
                entity.getType() == ModEntities.PUNKLIN.get() ||
                entity.getType() == ModEntities.PIGSTROM.get();
    }

    private static void dropInstalledCyberware(LivingEntity entity, boolean scavenged) {
        if (!entity.hasData(ModMobAttachments.CYBERENTITY_CYBERWARE)) return;

        EntityCyberwareData data = entity.getData(ModMobAttachments.CYBERENTITY_CYBERWARE);
        if (data == null) return;

        boolean hadCorticalStack = hasCorticalStackInstalled(data);
        boolean capsuleDropped = false;
        float dropChance = getMobCyberwareDropChance(entity);

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null) continue;

                ItemStack installedStack = installed.getItem();
                if (installedStack == null || installedStack.isEmpty()) continue;
                if (shouldSuppressGangMeatLimbDrop(entity, installedStack)) continue;
                if (!shouldDropInstalledOnDeath(installedStack, slot)) continue;
                if (entity.getRandom().nextFloat() >= dropChance) continue;

                if (ModItems.BRAINUPGRADES_CORTICALSTACK != null && installedStack.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                    if (hadCorticalStack && !capsuleDropped) {
                        int xpPoints = entity.getRandom().nextInt(50, 251);
                        ItemStack capsule = XPCapsuleItem.makeCorruptedCapsule(xpPoints);
                        entity.spawnAtLocation(capsule);
                        capsuleDropped = true;
                    }
                }

                ItemStack drop = scavenged ? toScavengedVariant(installedStack) : toFreshVariant(installedStack);
                if (drop.isEmpty()) continue;

                entity.spawnAtLocation(drop);
            }
        }
    }

    private static boolean shouldSuppressGangMeatLimbDrop(LivingEntity entity, ItemStack stack) {
        return isCyberPiglinGangEntity(entity) && isMeatLimbBodypart(stack);
    }

    private static boolean isCyberPiglinGangEntity(LivingEntity entity) {
        if (entity == null) return false;

        return entity.getType() == ModEntities.HOGBOY.get()
                || entity.getType() == ModEntities.PUNKLIN.get()
                || entity.getType() == ModEntities.PIGSTROM.get();
    }

    private static boolean isMeatLimbBodypart(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        return stack.is(ModItems.BODYPART_RIGHTARM.get())
                || stack.is(ModItems.BODYPART_LEFTARM.get())
                || stack.is(ModItems.BODYPART_RIGHTLEG.get())
                || stack.is(ModItems.BODYPART_LEFTLEG.get());
    }

    private static float getMobCyberwareDropChance(LivingEntity entity) {
        if (entity != null && entity.getType() == ModEntities.SMASHER.get()) {
            return SMASHER_CYBERWARE_DROP_CHANCE;
        }
        if (entity.getType() == ModEntities.HOGBOY.get()) {
            return HOGBOY_CYBERWARE_DROP_CHANCE;
        }
        if (entity.getType() == ModEntities.PUNKLIN.get()) {
            return PUNKLIN_CYBERWARE_DROP_CHANCE;
        }
        if (entity.getType() == ModEntities.PIGSTROM.get()) {
            return PIGSTROM_CYBERWARE_DROP_CHANCE;
        }

        return MOB_CYBERWARE_DROP_CHANCE;
    }

    private static ItemStack toFreshVariant(ItemStack installedStack) {
        if (installedStack == null || installedStack.isEmpty()) return ItemStack.EMPTY;

        ItemStack out = installedStack.copy();
        out.setCount(1);
        return out;
    }

    private static ItemStack toScavengedVariant(ItemStack installedStack) {
        if (installedStack == null || installedStack.isEmpty()) return ItemStack.EMPTY;

        Item installedItem = installedStack.getItem();
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(installedItem);
        if (key == null) return ItemStack.EMPTY;
        if (!CreateCybernetics.MODID.equals(key.getNamespace())) return ItemStack.EMPTY;

        String path = key.getPath();
        if (path == null || path.isBlank()) return ItemStack.EMPTY;

        if (path.startsWith("scavenged_")) {
            ItemStack out = installedStack.copy();
            out.setCount(1);
            return out;
        }

        int firstUnderscore = path.indexOf('_');
        if (firstUnderscore < 0 || firstUnderscore + 1 >= path.length()) return ItemStack.EMPTY;

        String suffix = path.substring(firstUnderscore + 1);
        String scavengedPath = "scavenged_" + suffix;

        Item scavengedItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, scavengedPath));
        if (scavengedItem == null) return ItemStack.EMPTY;
        if (scavengedItem == net.minecraft.world.item.Items.AIR) return ItemStack.EMPTY;

        return new ItemStack(scavengedItem);
    }

    private static void copyCybereyeCfg(Player from, Player to) {
        if (from == null || to == null) return;

        CompoundTag oldRoot = from.getPersistentData().getCompound(CybereyeVisualConfig.NBT_ROOT);
        if (oldRoot == null || oldRoot.isEmpty()) return;

        to.getPersistentData().put(CybereyeVisualConfig.NBT_ROOT, oldRoot.copy());
    }

    private static void syncCybereyeCfgToClients(ServerPlayer player) {
        if (player == null) return;

        CompoundTag root = player.getPersistentData().getCompound(CybereyeVisualConfig.NBT_ROOT);
        CybereyeVisualConfig.Layout layout = CybereyeVisualConfig.readFromNbt(root);

        CybereyeIrisSyncS2CPayload out = CybereyeIrisSyncS2CPayload.from(player.getUUID(), layout);

        PacketDistributor.sendToPlayer(player, out);
        PacketDistributor.sendToPlayersTrackingEntity(player, out);
    }

    private static void dropChipwareShards(ServerPlayer player, PlayerCyberwareData data) {
        for (int i = 0; i < PlayerCyberwareData.CHIPWARE_SLOT_COUNT; i++) {
            ItemStack st = data.getChipwareStack(i);
            if (st == null || st.isEmpty()) continue;
            if (!st.is(ModTags.Items.DATA_SHARDS)) continue;

            ItemStack drop = st.copy();
            drop.setCount(1);

            player.spawnAtLocation(drop);
            data.setChipwareStack(i, ItemStack.EMPTY);
        }
    }

    private static void dropCyberdeckShards(ServerPlayer player, PlayerCyberwareData data) {
        for (int i = 0; i < PlayerCyberwareData.CYBERDECK_SLOT_COUNT; i++) {
            ItemStack st = data.getCyberdeckStack(i);
            if (st == null || st.isEmpty()) continue;
            if (!st.is(ModTags.Items.QUICKHACK_SHARDS)) continue;

            ItemStack drop = st.copy();
            drop.setCount(1);

            player.spawnAtLocation(drop);
            data.setCyberdeckStack(i, ItemStack.EMPTY);
        }
    }

    private static void dropSpinalInjectorInventory(ServerPlayer player, PlayerCyberwareData data) {
        for (int i = 0; i < SpinalInjectorItem.SLOT_COUNT; i++) {
            ItemStack st = data.getSpinalInjectorStack(i);
            if (st == null || st.isEmpty()) continue;

            player.spawnAtLocation(st.copy());
            data.setSpinalInjectorStack(i, ItemStack.EMPTY);
        }
    }

    private static void dropArmCannonInventory(ServerPlayer player, PlayerCyberwareData data) {
        boolean droppedAny = false;

        for (int i = 0; i < ArmCannonItem.SLOT_COUNT; i++) {
            ItemStack st = data.getArmCannonStack(i);
            if (st == null || st.isEmpty()) continue;

            player.spawnAtLocation(st.copy());
            data.setArmCannonStack(i, ItemStack.EMPTY);
            droppedAny = true;
        }

        if (droppedAny) {
            clearInstalledArmCannonNbt(player);
            return;
        }

        ItemStack installedArmCannon = getInstalledArmCannonStack(player);
        if (installedArmCannon.isEmpty()) return;

        SimpleContainer temp = new SimpleContainer(ArmCannonItem.SLOT_COUNT);
        ArmCannonItem.loadFromInstalledStack(installedArmCannon, player.registryAccess(), temp);

        for (int i = 0; i < ArmCannonItem.SLOT_COUNT; i++) {
            ItemStack st = temp.getItem(i);
            if (st == null || st.isEmpty()) continue;

            player.spawnAtLocation(st.copy());
            temp.setItem(i, ItemStack.EMPTY);
        }

        ArmCannonItem.saveIntoInstalledStack(installedArmCannon, player.registryAccess(), temp);

        for (int i = 0; i < ArmCannonItem.SLOT_COUNT; i++) {
            data.setArmCannonStack(i, ItemStack.EMPTY);
        }
    }

    private static void dropHeatEngineInventory(ServerPlayer player, PlayerCyberwareData data) {
        for (int i = 0; i < PlayerCyberwareData.HEAT_ENGINE_SLOT_COUNT; i++) {
            ItemStack st = data.getHeatEngineStack(i);
            if (st == null || st.isEmpty()) continue;

            player.spawnAtLocation(st.copy());
            data.setHeatEngineStack(i, ItemStack.EMPTY);
        }
    }

    private static void dropFaceplateMaskInventory(ServerPlayer player, PlayerCyberwareData data) {
        ItemStack stored = data.removeFaceplateMaskStack();
        if (stored.isEmpty()) return;

        player.spawnAtLocation(stored.copy());
        clearFaceplateAliasWithoutReturningMask(player);
    }

    private static void clearFaceplateAliasWithoutReturningMask(ServerPlayer player) {
        CompoundTag persistentData = player.getPersistentData();

        persistentData.remove("cc_faceplate_alias");
        persistentData.putBoolean("cc_faceplate_active", false);

        player.setCustomName(null);
        player.setCustomNameVisible(false);

        player.refreshDisplayName();
        player.refreshTabListName();
    }

    private static ItemStack getInstalledArmCannonStack(ServerPlayer player) {
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) return ItemStack.EMPTY;

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (InstalledCyberware inst : arr) {
                if (inst == null) continue;

                ItemStack st = inst.getItem();
                if (st == null || st.isEmpty()) continue;

                if (st.is(ModItems.ARMUPGRADES_ARMCANNON.get())) {
                    return st;
                }
            }
        }

        return ItemStack.EMPTY;
    }

    private static void clearInstalledArmCannonNbt(ServerPlayer player) {
        ItemStack installedArmCannon = getInstalledArmCannonStack(player);
        if (installedArmCannon.isEmpty()) return;

        SimpleContainer empty = new SimpleContainer(ArmCannonItem.SLOT_COUNT);
        ArmCannonItem.saveIntoInstalledStack(installedArmCannon, player.registryAccess(), empty);
    }

    private static ItemStack sanitizeStoredInventoryNbtForDeathDrop(ItemStack stack, HolderLookup.Provider provider) {
        if (stack == null || stack.isEmpty()) return ItemStack.EMPTY;

        ItemStack copy = stack.copy();
        copy.setCount(1);

        if (copy.is(ModItems.BONEUPGRADES_SPINALINJECTOR.get())) {
            SimpleContainer empty = new SimpleContainer(SpinalInjectorItem.SLOT_COUNT);
            int[] counts = new int[SpinalInjectorItem.SLOT_COUNT];
            SpinalInjectorItem.saveIntoInstalledStack(copy, provider, empty, counts);
            return copy;
        }

        if (copy.is(ModItems.ARMUPGRADES_ARMCANNON.get())) {
            SimpleContainer empty = new SimpleContainer(ArmCannonItem.SLOT_COUNT);
            ArmCannonItem.saveIntoInstalledStack(copy, provider, empty);
            return copy;
        }

        return copy;
    }

    private static void clearTransferredStoredInventories(PlayerCyberwareData data) {
        if (data == null) return;

        data.clearChipwareInventory();
        data.clearCyberdeckInventory();
        data.clearSpinalInjectorInventory();
        data.clearArmCannonInventory();
        data.clearFaceplateMaskInventory();

        for (int i = 0; i < PlayerCyberwareData.HEAT_ENGINE_SLOT_COUNT; i++) {
            data.setHeatEngineStack(i, ItemStack.EMPTY);
        }
    }

    private static boolean shouldDropInstalledOnDeath(ItemStack installedStack, CyberwareSlot slot) {
        if (installedStack.isEmpty()) return false;
        if (installedStack.getItem() instanceof ICyberwareItem cw) {
            return cw.dropsOnDeath(installedStack, slot);
        }
        return true;
    }

    private static boolean hasCorticalStackInstalled(ServerPlayer player) {
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) return false;

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (InstalledCyberware inst : arr) {
                if (inst == null) continue;
                ItemStack st = inst.getItem();
                if (st == null || st.isEmpty()) continue;

                if (ModItems.BRAINUPGRADES_CORTICALSTACK != null) {
                    if (st.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static boolean hasCorticalStackInstalled(EntityCyberwareData data) {
        if (data == null) return false;

        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (InstalledCyberware inst : arr) {
                if (inst == null) continue;
                ItemStack st = inst.getItem();
                if (st == null || st.isEmpty()) continue;

                if (ModItems.BRAINUPGRADES_CORTICALSTACK != null && st.is(ModItems.BRAINUPGRADES_CORTICALSTACK.get())) {
                    return true;
                }
            }
        }

        return false;
    }

    private static int totalXpForLevel(int level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) (2.5 * level * level - 40.5 * level + 360);
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    private static int getTotalXpPoints(Player player) {
        int level = player.experienceLevel;
        int base = totalXpForLevel(level);
        int toNext = player.getXpNeededForNextLevel();
        int within = Math.round(player.experienceProgress * (float) toNext);
        return Math.max(0, base + within);
    }

    @SubscribeEvent
    public static void onExperienceDrop(LivingExperienceDropEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.level().isClientSide) return;
        if (player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;

        boolean implantCaused = player.getPersistentData().contains(KEY_LAST_DEATH_IMPLANT_CAUSED)
                ? player.getPersistentData().getBoolean(KEY_LAST_DEATH_IMPLANT_CAUSED)
                : isImplantCaused(player.getLastDamageSource());
        if (shouldKeepCyberware(player, implantCaused)) return;

        if (hasCorticalStackInstalled(player)) {
            event.setDroppedExperience(0);
        }
    }

    private static void reapplyInstalledCyberwareHooks(ServerPlayer player, PlayerCyberwareData data) {
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware inst = arr[i];
                if (inst == null) continue;

                ItemStack st = inst.getItem();
                if (st == null || st.isEmpty()) continue;
                if (!data.isEnabled(slot, i)) continue;

                if (st.getItem() instanceof ICyberwareItem cw) {
                    cw.onInstalled(player);
                }
            }
        }
    }

    private static void repairDefaultOrgans(PlayerCyberwareData data) {
        data.getAll().forEach((slot, installedInSlot) -> {
            for (InstalledCyberware installed : installedInSlot) {
                if (installed != null && DefaultOrgans.isOrganForSlot(installed.getItem(), slot)
                        && !installed.isAtMaxDurability()) {
                    installed.setToMaxDurability();
                }
            }
        });
    }

    private static void repopulateMissingDefaultOrgansAfterKeepCyberwareDeath(PlayerCyberwareData data) {
        if (data == null) return;

        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.BRAIN_ITEMS, CyberwareSlot.BRAIN);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.EYE_ITEMS, CyberwareSlot.EYES);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.HEART_ITEMS, CyberwareSlot.HEART);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.LUNGS_ITEMS, CyberwareSlot.LUNGS);

        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.LIVER_ITEMS, CyberwareSlot.ORGANS);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.INTESTINES_ITEMS, CyberwareSlot.ORGANS);

        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.BONE_ITEMS, CyberwareSlot.BONE);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.MUSCLE_ITEMS, CyberwareSlot.MUSCLE);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.SKIN_ITEMS, CyberwareSlot.SKIN);

        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.LEFTARM_ITEMS, CyberwareSlot.LARM);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.RIGHTARM_ITEMS, CyberwareSlot.RARM);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.LEFTLEG_ITEMS, CyberwareSlot.LLEG);
        restoreDefaultOrganGroupIfMissing(data, ModTags.Items.RIGHTLEG_ITEMS, CyberwareSlot.RLEG);
    }

    private static void restoreDefaultOrganGroupIfMissing(PlayerCyberwareData data, TagKey<Item> validOrganTag, CyberwareSlot slot) {
        if (hasAnyTagged(data, validOrganTag, slot)) {
            return;
        }

        restoreDefaultsForTag(data, validOrganTag, slot);
        if (!hasAnyTagged(data, validOrganTag, slot)) {
            installDefaultForTagIntoFirstOpenSlot(data, validOrganTag, slot);
        }
    }

    private static void restoreDefaultsForTag(PlayerCyberwareData data, TagKey<Item> validOrganTag, CyberwareSlot slot) {
        int mappedSize = RobosurgeonSlotMap.mappedSize(slot);

        for (int i = 0; i < mappedSize; i++) {
            ItemStack def = DefaultOrgans.get(slot, i);
            if (def == null || def.isEmpty()) continue;
            if (!def.is(validOrganTag)) continue;

            InstalledCyberware existing = data.get(slot, i);
            ItemStack existingStack = existing != null && existing.getItem() != null
                    ? existing.getItem()
                    : ItemStack.EMPTY;

            if (!existingStack.isEmpty()) {
                continue;
            }

            ItemStack restored = def.copy();
            restored.setCount(1);

            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null || i < 0 || i >= arr.length) continue;

            InstalledCyberware restoredCyberware = new InstalledCyberware(restored, slot, i, 0);
            restoredCyberware.setPowered(true);

            arr[i] = restoredCyberware;
            data.setEnabled(slot, i, true);
        }
    }

    private static boolean hasAnyTagged(PlayerCyberwareData data, TagKey<Item> tag, CyberwareSlot... slots) {
        if (data == null || tag == null || slots == null) return false;

        for (CyberwareSlot slot : slots) {
            InstalledCyberware[] arr = data.getAll().get(slot);
            if (arr == null) continue;

            for (InstalledCyberware installed : arr) {
                if (installed == null) continue;

                ItemStack stack = installed.getItem();
                if (stack == null || stack.isEmpty()) continue;

                if (stack.is(tag)) {
                    return true;
                }
            }
        }

        return false;
    }

    private static void restoreDefaultHeartIfUnpoweredCyberheartWouldSoftlock(PlayerCyberwareData data) {
        if (data == null) return;

        if (!data.hasSpecificItem(ModItems.HEARTUPGRADES_CYBERHEART.get(), CyberwareSlot.HEART)) {
            return;
        }

        if (data.hasAnyTagged(ModTags.Items.ENERGY_GENERATING_CYBERWARE, CyberwareSlot.values())) {
            return;
        }

        installDefaultForTagIntoFirstOpenSlot(data, ModTags.Items.HEART_ITEMS, CyberwareSlot.HEART);
    }

    private static void installDefaultForTagIntoFirstOpenSlot(PlayerCyberwareData data, TagKey<Item> defaultTag, CyberwareSlot slot) {
        if (data == null || defaultTag == null || slot == null) return;

        InstalledCyberware[] arr = data.getAll().get(slot);
        if (arr == null) return;

        int mappedSize = RobosurgeonSlotMap.mappedSize(slot);

        for (int defaultIndex = 0; defaultIndex < mappedSize; defaultIndex++) {
            ItemStack def = DefaultOrgans.get(slot, defaultIndex);
            if (def == null || def.isEmpty()) continue;
            if (!def.is(defaultTag)) continue;

            for (int installIndex = 0; installIndex < arr.length; installIndex++) {
                InstalledCyberware existing = arr[installIndex];
                ItemStack existingStack = existing != null && existing.getItem() != null
                        ? existing.getItem()
                        : ItemStack.EMPTY;

                if (!existingStack.isEmpty()) {
                    continue;
                }

                ItemStack restored = def.copy();
                restored.setCount(1);

                InstalledCyberware restoredCyberware = new InstalledCyberware(restored, slot, installIndex, 0);
                restoredCyberware.setPowered(true);

                arr[installIndex] = restoredCyberware;
                data.setEnabled(slot, installIndex, true);
                return;
            }
        }
    }
}
