package com.perigrine3.createcybernetics.expansion.client.clone;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.client.model.AttachmentAnchor;
import com.perigrine3.createcybernetics.client.model.MantisBladeAttachmentModel;
import com.perigrine3.createcybernetics.client.model.PlayerAttachmentManager;
import com.perigrine3.createcybernetics.client.skin.SkinModifierManager;
import com.perigrine3.createcybernetics.client.skin.SkinModifierState;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Bounded client-side cache for Cloning Capsule rendering:
 * <ul>
 *   <li>Non-blocking owner {@link PlayerSkin} lookups with {@link DefaultPlayerSkin} fallback</li>
 *   <li>Cached 3D cyberware attachments reusing {@link PlayerAttachmentManager} models, textures, and transforms</li>
 *   <li>Cached {@link SkinModifierState} overlays/highlights resolved via {@link SkinModifierManager} only on change</li>
 *   <li>Per-capsule ambient particle throttling by game tick</li>
 * </ul>
 */
public final class CloneVisualCache {

    private static final int MAX_SKIN_ENTRIES = 64;
    private static final int MAX_VISUAL_ENTRIES = 128;
    private static final int MAX_PARTICLE_ENTRIES = 128;

    private static final ResourceLocation CLAWS_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_claws");
    private static final ResourceLocation DRILL_FIST_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_drillfist");
    private static final ResourceLocation OCELOT_PAWS_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_ocelotpaws");
    private static final ResourceLocation CALF_PROPELLER_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_propellers");
    private static final ResourceLocation SPUR_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_spurs");
    private static final ResourceLocation GUARDIAN_EYE_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wetware_guardianeye");
    private static final ResourceLocation WARDEN_ANTLERS_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wetware_wardenantlers");
    private static final ResourceLocation NEURAL_PROCESSOR_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "brainupgrades_neuralprocessor");
    private static final ResourceLocation RIPPER_CLAW_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_ripperclaw");
    private static final ResourceLocation ARC_CANNON_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_arccannon");
    private static final ResourceLocation VAMPYRES_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "lungsupgrades_vampyres");

    @Nullable
    private static ClientLevel cachedLevel;

    private static final Map<UUID, PlayerSkin> SKIN_CACHE = createLruMap(MAX_SKIN_ENTRIES);
    private static final Set<UUID> SKIN_FETCH_IN_FLIGHT = new HashSet<>();
    private static final Map<BlockPos, CachedCloneVisuals> VISUAL_CACHE = createLruMap(MAX_VISUAL_ENTRIES);
    private static final Map<BlockPos, Long> LAST_PARTICLE_TICK = createLruMap(MAX_PARTICLE_ENTRIES);

    private static boolean itemsResolved = false;
    @Nullable private static Item clawsItem;
    @Nullable private static Item drillItem;
    @Nullable private static Item pawsItem;
    @Nullable private static Item calfPropellerItem;
    @Nullable private static Item spurItem;
    @Nullable private static Item guardianEyeItem;
    @Nullable private static Item wardenAntlersItem;
    @Nullable private static Item neuralProcessorItem;
    @Nullable private static Item ripperClawItem;
    @Nullable private static Item arcCannonItem;
    @Nullable private static Item vampyresItem;

    @Nullable private static MantisBladeAttachmentModel cachedMantisModel;
    private static net.minecraft.client.model.geom.ModelPart[] cachedMantisParts = new net.minecraft.client.model.geom.ModelPart[0];

    private CloneVisualCache() {
    }

    /**
     * Clears all cached clone skins, visuals, particle timestamps, and level references.
     * Safe to call on client disconnect, level unload, and resource reload (F3+T).
     */
    public static void clear() {
        cachedLevel = null;
        VISUAL_CACHE.clear();
        LAST_PARTICLE_TICK.clear();
        SKIN_CACHE.clear();
        SKIN_FETCH_IN_FLIGHT.clear();
        cachedMantisModel = null;
        cachedMantisParts = new net.minecraft.client.model.geom.ModelPart[0];
    }

    /**
     * Clears caches only if they belong to the unloading {@link ClientLevel}.
     */
    public static void clearIfLevel(@Nullable ClientLevel level) {
        if (level != null && cachedLevel == level) {
            clear();
        }
    }

    static void ensureLevel(ClientLevel level) {
        if (cachedLevel != level) {
            clear();
            cachedLevel = level;
        }
    }

    /**
     * Resolves an owner's {@link PlayerSkin} without ever blocking on network/HTTP on the render thread.
     * Prefers online {@link PlayerInfo}, then local async cache, falling back immediately to {@link DefaultPlayerSkin}.
     */
    static PlayerSkin resolveSkin(Minecraft mc, UUID ownerUuid) {
        if (mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(ownerUuid);
            if (info != null) {
                PlayerSkin liveSkin = info.getSkin();
                SKIN_CACHE.put(ownerUuid, liveSkin);
                return liveSkin;
            }
        }

        PlayerSkin cached = SKIN_CACHE.get(ownerUuid);
        if (cached != null) {
            return cached;
        }

        PlayerSkin fallback = DefaultPlayerSkin.get(ownerUuid);
        SKIN_CACHE.put(ownerUuid, fallback);

        if (SKIN_FETCH_IN_FLIGHT.add(ownerUuid)) {
            GameProfile profile = new GameProfile(ownerUuid, "");
            try {
                mc.getSkinManager().getOrLoad(profile).whenComplete((loadedSkin, throwable) ->
                        mc.execute(() -> {
                            SKIN_FETCH_IN_FLIGHT.remove(ownerUuid);
                            if (throwable == null && loadedSkin != null) {
                                SKIN_CACHE.put(ownerUuid, loadedSkin);
                            }
                        })
                );
            } catch (Exception ignored) {
                SKIN_FETCH_IN_FLIGHT.remove(ownerUuid);
            }
        }

        return fallback;
    }

    /**
     * Returns cached 3D cyberware attachments and skin overlays for a capsule, rebuilding only
     * when {@code bodyId}, {@code modelType}, or the body's cyberware contents actually change.
     */
    static CachedCloneVisuals getOrBuildVisuals(
            ClientLevel level,
            BlockPos pos,
            UUID bodyId,
            PlayerSkin.Model modelType,
            @Nullable PlayerCyberwareData cyberwareData
    ) {
        if (cyberwareData == null) {
            VISUAL_CACHE.remove(pos);
            return CachedCloneVisuals.EMPTY;
        }

        int loadoutVersion = cyberwareData.getLoadoutVersion();

        // O(1) fast path: when the BE holds the exact same data instance at the same version, skip fingerprinting.
        CachedCloneVisuals existing = VISUAL_CACHE.get(pos);
        if (existing != null
                && existing.bodyId.equals(bodyId)
                && existing.modelType == modelType
                && existing.dataRef.get() == cyberwareData
                && existing.loadoutVersion == loadoutVersion) {
            return existing;
        }

        int fingerprint = computeCyberwareFingerprint(cyberwareData);

        // Fast path when BE holds a deserialized copy whose contents match the already-cached fingerprint.
        if (existing != null
                && existing.bodyId.equals(bodyId)
                && existing.modelType == modelType
                && existing.fingerprint == fingerprint) {
            CachedCloneVisuals refreshed = new CachedCloneVisuals(
                    bodyId,
                    modelType,
                    fingerprint,
                    new WeakReference<>(cyberwareData),
                    loadoutVersion,
                    existing.attachments,
                    existing.skinState
            );
            VISUAL_CACHE.put(pos.immutable(), refreshed);
            return refreshed;
        }

        List<ResolvedAttachment> attachments = buildAttachments(cyberwareData);
        SkinModifierState skinState = buildSkinState(level, bodyId, cyberwareData, level.registryAccess());

        CachedCloneVisuals built = new CachedCloneVisuals(
                bodyId,
                modelType,
                fingerprint,
                new WeakReference<>(cyberwareData),
                loadoutVersion,
                attachments,
                skinState
        );
        VISUAL_CACHE.put(pos.immutable(), built);
        return built;
    }

    /**
     * Checks whether an ambient particle may spawn for {@code pos} on this game tick.
     * Guarantees particles are throttled by tick count rather than rendered frame rate.
     */
    static boolean shouldSpawnParticle(BlockPos pos, long gameTime, int intervalTicks) {
        Long last = LAST_PARTICLE_TICK.get(pos);
        if (last != null && gameTime >= last && (gameTime - last) < intervalTicks) {
            return false;
        }
        LAST_PARTICLE_TICK.put(pos.immutable(), gameTime);
        return true;
    }

    private static int computeCyberwareFingerprint(PlayerCyberwareData data) {
        int h = 17;
        for (Map.Entry<CyberwareSlot, InstalledCyberware[]> entry : data.getAll().entrySet()) {
            CyberwareSlot slot = entry.getKey();
            InstalledCyberware[] arr = entry.getValue();
            if (arr == null) {
                continue;
            }
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware cw = arr[i];
                if (cw == null) {
                    continue;
                }
                ItemStack stack = cw.getItem();
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                h = 31 * h + slot.ordinal();
                h = 31 * h + i;
                h = 31 * h + System.identityHashCode(stack.getItem());
                h = 31 * h + (data.isEnabled(slot, i) ? 1 : 0);
                h = 31 * h + (stack.isEnchanted() ? 1 : 0);
                if (data.isDyed(slot, i)) {
                    h = 31 * h + 7;
                    h = 31 * h + data.dyeColor(slot, i);
                }
                h = 31 * h + data.secondaryDyeColor(slot, i);
            }
        }
        return h;
    }

    @Nullable
    private static SkinModifierState buildSkinState(
            ClientLevel level,
            UUID bodyId,
            PlayerCyberwareData data,
            HolderLookup.Provider registries
    ) {
        try {
            CompoundTag snapshot = data.serializeNBT(registries);
            if (snapshot.isEmpty()) {
                return null;
            }
            // Use storedBodyId (never ownerUuid) so SkinModifierManager's player cache for the real online player is untouched.
            RemotePlayer proxy = new RemotePlayer(level, new GameProfile(bodyId, ""));
            CompoundTag pd = proxy.getPersistentData();
            pd.putBoolean(PlayerCyberwareData.HOLO_SNAPSHOT_FLAG, true);
            pd.put(PlayerCyberwareData.HOLO_SNAPSHOT_CYBERWARE, snapshot);
            pd.putBoolean(SkinModifierManager.JACKED_IN_STANDIN_FLAG, true);
            return SkinModifierManager.getPlayerSkinState(proxy);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static List<ResolvedAttachment> buildAttachments(PlayerCyberwareData data) {
        ensureItemsResolved();
        List<ResolvedAttachment> list = new ArrayList<>();

        for (Map.Entry<CyberwareSlot, InstalledCyberware[]> entry : data.getAll().entrySet()) {
            CyberwareSlot slot = entry.getKey();
            InstalledCyberware[] arr = entry.getValue();
            if (arr == null) {
                continue;
            }
            AttachmentAnchor anchor = mapSlotToAnchor(slot);
            if (anchor == null) {
                continue;
            }

            for (int idx = 0; idx < arr.length; idx++) {
                InstalledCyberware cw = arr[idx];
                if (cw == null) {
                    continue;
                }
                ItemStack stack = cw.getItem();
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                boolean glint = stack.isEnchanted();

                if (isMantisBladeItem(stack)) {
                    ResourceLocation tex = PlayerAttachmentManager.mantisBladeTextureFor(stack);
                    list.add(new ResolvedAttachment(anchor, tex, 0xFFFFFFFF, glint, AttachmentKind.MANTIS_BLADE));
                    continue;
                }
                if (arcCannonItem != null && stack.is(arcCannonItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.ARC_CANNON_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.ARC_CANNON));
                }

                if (!data.isEnabled(slot, idx)) {
                    continue;
                }

                if (vampyresItem != null && stack.is(vampyresItem)) {
                    list.add(new ResolvedAttachment(AttachmentAnchor.HEAD, PlayerAttachmentManager.VAMPYRES_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.VAMPYRES));
                    continue;
                }
                if (clawsItem != null && stack.is(clawsItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.CLAWS_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.CLAWS));
                    continue;
                }
                if (drillItem != null && stack.is(drillItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.DRILL_FIST_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.DRILL_FIST));
                }
                if (pawsItem != null && stack.is(pawsItem)) {
                    boolean dyed = data.isDyed(slot, idx);
                    ResourceLocation tex = dyed ? PlayerAttachmentManager.OCELOT_PAWS_DYED : PlayerAttachmentManager.OCELOT_PAWS_TEXTURE;
                    int color = dyed ? data.dyeColor(slot, idx) : 0xFFFFFFFF;
                    list.add(new ResolvedAttachment(anchor, tex, color, glint, AttachmentKind.OCELOT_PAWS));
                }
                if (calfPropellerItem != null && stack.is(calfPropellerItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.CALF_PROPELLER_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.CALF_PROPELLER));
                }
                if (spurItem != null && stack.is(spurItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.SPUR_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.SPURS));
                }
                if (wardenAntlersItem != null && stack.is(wardenAntlersItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.WARDEN_ANTLERS_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.WARDEN_ANTLERS));
                }
                if (neuralProcessorItem != null && stack.is(neuralProcessorItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.NEURAL_PROCESSOR_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.NEURAL_PROCESSOR));
                }
                if (ripperClawItem != null && stack.is(ripperClawItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.RIPPER_CLAW_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.RIPPER_CLAW));
                }
                if (guardianEyeItem != null && stack.is(guardianEyeItem)) {
                    list.add(new ResolvedAttachment(anchor, PlayerAttachmentManager.GUARDIAN_EYE_TEXTURE, 0xFFFFFFFF, glint, AttachmentKind.GUARDIAN_EYE));
                }
            }
        }

        return list.isEmpty() ? List.of() : Collections.unmodifiableList(list);
    }

    private static void ensureItemsResolved() {
        if (itemsResolved) {
            return;
        }
        clawsItem = itemOrNull(CLAWS_ID);
        drillItem = itemOrNull(DRILL_FIST_ID);
        pawsItem = itemOrNull(OCELOT_PAWS_ID);
        calfPropellerItem = itemOrNull(CALF_PROPELLER_ID);
        spurItem = itemOrNull(SPUR_ID);
        guardianEyeItem = itemOrNull(GUARDIAN_EYE_ID);
        wardenAntlersItem = itemOrNull(WARDEN_ANTLERS_ID);
        neuralProcessorItem = itemOrNull(NEURAL_PROCESSOR_ID);
        ripperClawItem = itemOrNull(RIPPER_CLAW_ID);
        arcCannonItem = itemOrNull(ARC_CANNON_ID);
        vampyresItem = itemOrNull(VAMPYRES_ID);
        itemsResolved = true;
    }

    @Nullable
    private static Item itemOrNull(ResourceLocation id) {
        return BuiltInRegistries.ITEM.containsKey(id) ? BuiltInRegistries.ITEM.get(id) : null;
    }

    private static boolean isMantisBladeItem(ItemStack stack) {
        return stack.is(ModItems.ARMUPGRADES_MANTISBLADE_IRON.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_COPPER.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_TITANIUM.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_GOLD.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_DIAMOND.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_NETHERITE.get());
    }

    @Nullable
    private static AttachmentAnchor mapSlotToAnchor(CyberwareSlot slot) {
        return switch (slot) {
            case LARM -> AttachmentAnchor.LEFT_ARM;
            case RARM -> AttachmentAnchor.RIGHT_ARM;
            case LLEG -> AttachmentAnchor.LEFT_LEG;
            case RLEG -> AttachmentAnchor.RIGHT_LEG;
            case ORGANS, HEART, LUNGS -> AttachmentAnchor.BODY;
            case EYES, BRAIN -> AttachmentAnchor.HEAD;
            default -> null;
        };
    }

    private static void applySlimArmOffset(PoseStack pose, AttachmentAnchor anchor, PlayerSkin.Model modelType, boolean outerFace) {
        if (modelType != PlayerSkin.Model.SLIM) {
            return;
        }
        float magnitude = outerFace ? (1.0F / 16.0F) : (0.5F / 16.0F);
        float inwardOffset = (anchor == AttachmentAnchor.RIGHT_ARM) ? magnitude : -magnitude;
        pose.translate(inwardOffset, 0.0F, 0.0F);
    }

    private static void resetMantisBladePose(MantisBladeAttachmentModel model) {
        if (cachedMantisModel != model) {
            cachedMantisModel = model;
            cachedMantisParts = model.root().getAllParts().toArray(net.minecraft.client.model.geom.ModelPart[]::new);
        }
        for (net.minecraft.client.model.geom.ModelPart part : cachedMantisParts) {
            part.resetPose();
        }
    }

    private static <K, V> Map<K, V> createLruMap(int maxEntries) {
        return new LinkedHashMap<>(16, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > maxEntries;
            }
        };
    }

    enum AttachmentKind {
        CLAWS,
        DRILL_FIST,
        OCELOT_PAWS,
        CALF_PROPELLER,
        SPURS,
        GUARDIAN_EYE,
        WARDEN_ANTLERS,
        NEURAL_PROCESSOR,
        RIPPER_CLAW,
        ARC_CANNON,
        MANTIS_BLADE,
        VAMPYRES
    }

    record ResolvedAttachment(
            AttachmentAnchor anchor,
            ResourceLocation texture,
            int color,
            boolean glint,
            AttachmentKind kind
    ) {
        Model resolveAndPoseModel(PoseStack poseStack, PlayerSkin.Model modelType) {
            return switch (kind) {
                case CLAWS -> {
                    applySlimArmOffset(poseStack, anchor, modelType, false);
                    PlayerAttachmentManager.applyKnuckleClawTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.clawsModel();
                }
                case DRILL_FIST -> {
                    applySlimArmOffset(poseStack, anchor, modelType, false);
                    PlayerAttachmentManager.applyDrillFistTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.drillModel();
                }
                case OCELOT_PAWS -> {
                    PlayerAttachmentManager.applyOcelotPawsTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.pawsModel();
                }
                case CALF_PROPELLER -> {
                    PlayerAttachmentManager.applyCalfPropellerTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.calfPropellerModel();
                }
                case SPURS -> {
                    PlayerAttachmentManager.applySpursTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.spurModel();
                }
                case GUARDIAN_EYE -> {
                    PlayerAttachmentManager.applyGuardianEyeTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.guardianEyeModel();
                }
                case WARDEN_ANTLERS -> {
                    PlayerAttachmentManager.applyWardenAntlersTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.wardenAntlersModel();
                }
                case NEURAL_PROCESSOR -> {
                    PlayerAttachmentManager.applyNeuralProcessorTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.neuralProcessorModel();
                }
                case RIPPER_CLAW -> {
                    applySlimArmOffset(poseStack, anchor, modelType, true);
                    PlayerAttachmentManager.applyRipperClawTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.ripperClawModel();
                }
                case ARC_CANNON -> {
                    applySlimArmOffset(poseStack, anchor, modelType, true);
                    PlayerAttachmentManager.applyArcCannonProngsTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.arcCannonProngsModel();
                }
                case MANTIS_BLADE -> {
                    applySlimArmOffset(poseStack, anchor, modelType, true);
                    PlayerAttachmentManager.applyMantisBladeTransform(poseStack, anchor);
                    MantisBladeAttachmentModel model = PlayerAttachmentManager.mantisBladeModel();
                    // Keep tank clone blades closed and isolated from any live player's swing animation
                    // without allocating a Stream from getAllParts() every frame.
                    resetMantisBladePose(model);
                    yield model;
                }
                case VAMPYRES -> {
                    PlayerAttachmentManager.applyVampyresTransform(poseStack, anchor);
                    yield PlayerAttachmentManager.vampyresModel();
                }
            };
        }
    }

    static final class CachedCloneVisuals {
        static final CachedCloneVisuals EMPTY = new CachedCloneVisuals(
                new UUID(0L, 0L),
                PlayerSkin.Model.WIDE,
                0,
                new WeakReference<>(null),
                -1,
                List.of(),
                null
        );

        final UUID bodyId;
        final PlayerSkin.Model modelType;
        final int fingerprint;
        final WeakReference<PlayerCyberwareData> dataRef;
        final int loadoutVersion;
        final List<ResolvedAttachment> attachments;
        @Nullable final SkinModifierState skinState;

        CachedCloneVisuals(
                UUID bodyId,
                PlayerSkin.Model modelType,
                int fingerprint,
                WeakReference<PlayerCyberwareData> dataRef,
                int loadoutVersion,
                List<ResolvedAttachment> attachments,
                @Nullable SkinModifierState skinState
        ) {
            this.bodyId = bodyId;
            this.modelType = modelType;
            this.fingerprint = fingerprint;
            this.dataRef = dataRef;
            this.loadoutVersion = loadoutVersion;
            this.attachments = attachments;
            this.skinState = skinState;
        }
    }
}
