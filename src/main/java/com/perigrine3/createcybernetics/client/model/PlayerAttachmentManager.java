package com.perigrine3.createcybernetics.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PlayerAttachmentManager {

    private PlayerAttachmentManager() {}

    private static final class CachedState {
        WeakReference<PlayerCyberwareData> dataRef;
        int loadoutVersion;
        boolean crouching;
        final PlayerAttachmentState state = new PlayerAttachmentState();
    }

    private static final Map<UUID, CachedState> STATES = new HashMap<>();

    private static boolean itemsResolved = false;
    private static Item cachedClawsItem;
    private static Item cachedDrillItem;
    private static Item cachedPawsItem;
    private static Item cachedCalfPropellerItem;
    private static Item cachedSpurItem;
    private static Item cachedGuardianEyeItem;
    private static Item cachedWardenAntlersItem;
    private static Item cachedNeuralProcessorItem;
    private static Item cachedRipperClawItem;
    private static Item cachedArcCannonItem;
    private static Item cachedVampyresItem;
    private static boolean cachedHasMantisBladeItems;

    private static void ensureItemsResolved() {
        if (itemsResolved) return;
        cachedClawsItem = clawsItemOrNull();
        cachedDrillItem = drillFistItemOrNull();
        cachedPawsItem = ocelotPawsItemOrNull();
        cachedCalfPropellerItem = calfPropellerItemOrNull();
        cachedSpurItem = spurItemOrNull();
        cachedGuardianEyeItem = guardianEyeItemOrNull();
        cachedWardenAntlersItem = wardenAntlersItemOrNull();
        cachedNeuralProcessorItem = neuralProcessorItemOrNull();
        cachedRipperClawItem = ripperClawItemOrNull();
        cachedArcCannonItem = arcCannonItemOrNull();
        cachedVampyresItem = vampyresItemOrNull();
        cachedHasMantisBladeItems = mantisBladeItemsRegistered();
        itemsResolved = true;
    }

    // =========================
    // CLAWS
    // =========================
    private static final ResourceLocation CLAWS_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_claws");

    public static final ResourceLocation CLAWS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/claws.png");

    private static ClawAttachmentModel CLAW_MODEL;

    public static ClawAttachmentModel clawsModel() {
        if (CLAW_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(ClawAttachmentModel.LAYER);
            CLAW_MODEL = new ClawAttachmentModel(baked);
        }
        return CLAW_MODEL;
    }

    private static Item clawsItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(CLAWS_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(CLAWS_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // DRILL FIST
    // =========================
    private static final ResourceLocation DRILL_FIST_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_drillfist");

    public static final ResourceLocation DRILL_FIST_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/drill_fist.png");

    private static DrillFistAttachmentModel DRILL_MODEL;

    public static DrillFistAttachmentModel drillModel() {
        if (DRILL_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(DrillFistAttachmentModel.LAYER);
            DRILL_MODEL = new DrillFistAttachmentModel(baked);
        }
        return DRILL_MODEL;
    }

    private static Item drillFistItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(DRILL_FIST_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(DRILL_FIST_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // OCELOT PAWS
    // =========================
    private static final ResourceLocation OCELOT_PAWS_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_ocelotpaws");

    public static final ResourceLocation OCELOT_PAWS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/ocelot_paws.png");
    public static final ResourceLocation OCELOT_PAWS_DYED =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/ocelot_paws_dyed.png");

    private static OcelotPawsAttachmentModel PAWS_MODEL;

    public static OcelotPawsAttachmentModel pawsModel() {
        if (PAWS_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(OcelotPawsAttachmentModel.LAYER);
            PAWS_MODEL = new OcelotPawsAttachmentModel(baked);
        }
        return PAWS_MODEL;
    }

    private static Item ocelotPawsItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(OCELOT_PAWS_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(OCELOT_PAWS_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // CALF PROPELLER
    // =========================
    private static final ResourceLocation CALF_PROPELLER_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_propellers");

    public static final ResourceLocation CALF_PROPELLER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/calf_propeller.png");

    private static CalfPropellerAttachmentModel CALF_PROPELLER_MODEL;

    public static CalfPropellerAttachmentModel calfPropellerModel() {
        if (CALF_PROPELLER_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(CalfPropellerAttachmentModel.LAYER);
            CALF_PROPELLER_MODEL = new CalfPropellerAttachmentModel(baked);
        }
        return CALF_PROPELLER_MODEL;
    }

    private static Item calfPropellerItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(CALF_PROPELLER_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(CALF_PROPELLER_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // SPURS
    // =========================
    private static final ResourceLocation SPUR_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "legupgrades_spurs");

    public static final ResourceLocation SPUR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/spurs.png");

    private static SpursAttachmentModel SPUR_MODEL;

    public static SpursAttachmentModel spurModel() {
        if (SPUR_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(SpursAttachmentModel.LAYER);
            SPUR_MODEL = new SpursAttachmentModel(baked);
        }
        return SPUR_MODEL;
    }

    private static Item spurItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(SPUR_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(SPUR_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // GUARDIAN EYE
    // =========================
    private static final ResourceLocation GUARDIAN_EYE_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wetware_guardianeye");

    public static final ResourceLocation GUARDIAN_EYE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/guardian_eye.png");

    private static GuardianEyeAttachmentModel GUARDIAN_EYE_MODEL;

    public static GuardianEyeAttachmentModel guardianEyeModel() {
        if (GUARDIAN_EYE_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(GuardianEyeAttachmentModel.LAYER);
            GUARDIAN_EYE_MODEL = new GuardianEyeAttachmentModel(baked);
        }
        return GUARDIAN_EYE_MODEL;
    }

    private static Item guardianEyeItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(GUARDIAN_EYE_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(GUARDIAN_EYE_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // WARDEN ANTLERS
    // =========================
    private static final ResourceLocation WARDEN_ANTLERS_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "wetware_wardenantlers");

    public static final ResourceLocation WARDEN_ANTLERS_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/warden_antlers.png");

    private static WardenAntlersAttachmentModel WARDEN_ANTLERS_MODEL;

    public static WardenAntlersAttachmentModel wardenAntlersModel() {
        if (WARDEN_ANTLERS_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(WardenAntlersAttachmentModel.LAYER);
            WARDEN_ANTLERS_MODEL = new WardenAntlersAttachmentModel(baked);
        }
        return WARDEN_ANTLERS_MODEL;
    }

    private static Item wardenAntlersItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(WARDEN_ANTLERS_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(WARDEN_ANTLERS_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // NEURAL PROCESSOR PORT
    // =========================
    private static final ResourceLocation NEURAL_PROCESSOR_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "brainupgrades_neuralprocessor");

    public static final ResourceLocation NEURAL_PROCESSOR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/neural_processor_port.png");

    private static NeuralProcessorAttachmentModel NEURAL_PROCESSOR_MODEL;

    public static NeuralProcessorAttachmentModel neuralProcessorModel() {
        if (NEURAL_PROCESSOR_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(NeuralProcessorAttachmentModel.LAYER);
            NEURAL_PROCESSOR_MODEL = new NeuralProcessorAttachmentModel(baked);
        }
        return NEURAL_PROCESSOR_MODEL;
    }

    private static Item neuralProcessorItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(NEURAL_PROCESSOR_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(NEURAL_PROCESSOR_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // RIPPER CLAW
    // =========================
    private static final ResourceLocation RIPPER_CLAW_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_ripperclaw");

    public static final ResourceLocation RIPPER_CLAW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/ripper_claw.png");

    private static RipperClawAttachmentModel RIPPER_CLAW_MODEL;

    public static RipperClawAttachmentModel ripperClawModel() {
        if (RIPPER_CLAW_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(RipperClawAttachmentModel.LAYER);
            RIPPER_CLAW_MODEL = new RipperClawAttachmentModel(baked);
        }
        return RIPPER_CLAW_MODEL;
    }

    private static Item ripperClawItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(RIPPER_CLAW_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(RIPPER_CLAW_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // ARC CANNON PRONGS
    // =========================
    private static final ResourceLocation ARC_CANNON_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_arccannon");

    public static final ResourceLocation ARC_CANNON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/arc_cannon_prongs.png");

    private static ArcCannonProngsAttachmentModel ARC_CANNON_PRONGS_MODEL;

    public static ArcCannonProngsAttachmentModel arcCannonProngsModel() {
        if (ARC_CANNON_PRONGS_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(ArcCannonProngsAttachmentModel.LAYER);
            ARC_CANNON_PRONGS_MODEL = new ArcCannonProngsAttachmentModel(baked);
        }
        return ARC_CANNON_PRONGS_MODEL;
    }

    private static Item arcCannonItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(ARC_CANNON_ITEM_ID)) return null;
        Item item = BuiltInRegistries.ITEM.get(ARC_CANNON_ITEM_ID);
        return item == null ? null : item;
    }

    // =========================
    // MANTIS BLADE
    // =========================
    private static final ResourceLocation MANTIS_BLADE_IRON_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_iron");
    private static final ResourceLocation MANTIS_BLADE_COPPER_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_copper");
    private static final ResourceLocation MANTIS_BLADE_TITANIUM_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_titanium");
    private static final ResourceLocation MANTIS_BLADE_GOLD_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_gold");
    private static final ResourceLocation MANTIS_BLADE_DIAMOND_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_diamond");
    private static final ResourceLocation MANTIS_BLADE_NETHERITE_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "armupgrades_mantisblade_netherite");

    public static final ResourceLocation MANTIS_BLADE_CLOSED_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_closed.png");
    public static final ResourceLocation MANTIS_BLADE_IRON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_iron.png");
    public static final ResourceLocation MANTIS_BLADE_COPPER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_copper.png");
    public static final ResourceLocation MANTIS_BLADE_TITANIUM_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_titanium.png");
    public static final ResourceLocation MANTIS_BLADE_GOLD_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_gold.png");
    public static final ResourceLocation MANTIS_BLADE_DIAMOND_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_diamond.png");
    public static final ResourceLocation MANTIS_BLADE_NETHERITE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/mantis_blade_netherite.png");

    private static MantisBladeAttachmentModel MANTIS_BLADE_MODEL;

    public static MantisBladeAttachmentModel mantisBladeModel() {
        if (MANTIS_BLADE_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(MantisBladeAttachmentModel.LAYER);
            MANTIS_BLADE_MODEL = new MantisBladeAttachmentModel(baked);
        }
        return MANTIS_BLADE_MODEL;
    }

    private static boolean mantisBladeItemsRegistered() {
        return BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_IRON_ITEM_ID)
                || BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_COPPER_ITEM_ID)
                || BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_TITANIUM_ITEM_ID)
                || BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_GOLD_ITEM_ID)
                || BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_DIAMOND_ITEM_ID)
                || BuiltInRegistries.ITEM.containsKey(MANTIS_BLADE_NETHERITE_ITEM_ID);
    }

    private static boolean isMantisBladeItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;

        return stack.is(ModItems.ARMUPGRADES_MANTISBLADE_IRON.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_COPPER.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_TITANIUM.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_GOLD.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_DIAMOND.get())
                || stack.is(ModItems.ARMUPGRADES_MANTISBLADE_NETHERITE.get());
    }

    public static ResourceLocation mantisBladeTextureFor(ItemStack stack) {
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_IRON.get())) return MANTIS_BLADE_IRON_TEXTURE;
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_COPPER.get())) return MANTIS_BLADE_COPPER_TEXTURE;
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_TITANIUM.get())) return MANTIS_BLADE_TITANIUM_TEXTURE;
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_GOLD.get())) return MANTIS_BLADE_GOLD_TEXTURE;
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_DIAMOND.get())) return MANTIS_BLADE_DIAMOND_TEXTURE;
        if (stack.is(ModItems.ARMUPGRADES_MANTISBLADE_NETHERITE.get())) return MANTIS_BLADE_NETHERITE_TEXTURE;

        return MANTIS_BLADE_CLOSED_TEXTURE;
    }

    // =========================
    // VAMPYRES
    // =========================
    private static final ResourceLocation VAMPYRES_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "lungsupgrades_vampyres");

    public static final ResourceLocation VAMPYRES_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "textures/entity/vampyres_vials.png");

    private static VampyresAttachmentModel VAMPYRES_MODEL;

    public static VampyresAttachmentModel vampyresModel() {
        if (VAMPYRES_MODEL == null) {
            var baked = Minecraft.getInstance().getEntityModels().bakeLayer(VampyresAttachmentModel.LAYER);
            VAMPYRES_MODEL = new VampyresAttachmentModel(baked);
        }

        return VAMPYRES_MODEL;
    }

    private static Item vampyresItemOrNull() {
        if (!BuiltInRegistries.ITEM.containsKey(VAMPYRES_ITEM_ID)) return null;

        Item item = BuiltInRegistries.ITEM.get(VAMPYRES_ITEM_ID);
        return item == null ? null : item;
    }






    // =========================
    // STATE BUILD
    // =========================
    public static PlayerAttachmentState getState(AbstractClientPlayer player) {
        if (player == null) return null;

        PlayerCyberwareData data = PlayerCyberwareData.getForVisual(player, player.registryAccess());
        if (data == null) return null;

        int version = data.getLoadoutVersion();
        boolean crouching = player.isCrouching();

        CachedState entry = STATES.computeIfAbsent(player.getUUID(), id -> new CachedState());
        if (entry.dataRef != null
                && entry.dataRef.get() == data
                && entry.loadoutVersion == version
                && entry.crouching == crouching) {
            return entry.state;
        }

        ensureItemsResolved();

        PlayerAttachmentState state = entry.state;
        state.clear();

        entry.dataRef = new WeakReference<>(data);
        entry.loadoutVersion = version;
        entry.crouching = crouching;

        Item clawsItem = cachedClawsItem;
        Item drillItem = cachedDrillItem;
        Item pawsItem = cachedPawsItem;
        Item calfPropellerItem = cachedCalfPropellerItem;
        Item spurItem = cachedSpurItem;
        Item guardianEyeItem = cachedGuardianEyeItem;
        Item wardenAntlersItem = cachedWardenAntlersItem;
        Item neuralProcessorItem = cachedNeuralProcessorItem;
        Item ripperClawItem = cachedRipperClawItem;
        Item arcCannonItem = cachedArcCannonItem;
        Item vampyresItem = cachedVampyresItem;

        if (clawsItem == null && drillItem == null && ripperClawItem == null && pawsItem == null && calfPropellerItem == null
                && spurItem == null && guardianEyeItem == null && wardenAntlersItem == null && arcCannonItem == null
                && vampyresItem == null && neuralProcessorItem == null && !cachedHasMantisBladeItems) return state;

        for (var entrySlot : data.getAll().entrySet()) {
            CyberwareSlot slot = entrySlot.getKey();
            InstalledCyberware[] arr = entrySlot.getValue();
            if (arr == null) continue;
            AttachmentAnchor anchor = mapSlotToAnchor(slot);
            if (anchor == null) continue;
            for (int idx = 0; idx < arr.length; idx++) {
                InstalledCyberware cw = arr[idx];
                if (cw == null) continue;
                ItemStack stack = cw.getItem();
                if (stack == null || stack.isEmpty()) continue;



                if (cachedHasMantisBladeItems && isMantisBladeItem(stack)) {
                    boolean enabled = data.isEnabled(slot, idx);
                    state.add(new MantisBladeAttachment(anchor, slot, idx, stack, enabled), stack.isEnchanted());
                    continue;
                }

                if (arcCannonItem != null && stack.is(arcCannonItem)) {
                    state.add(new ArcCannonAttachment(anchor), stack.isEnchanted());
                }



                if (!data.isEnabled(slot, idx)) continue;

                if (vampyresItem != null && stack.is(vampyresItem)) {
                    state.add(new VampyresAttachment(AttachmentAnchor.HEAD), stack.isEnchanted());
                    continue;
                }

                if (clawsItem != null && stack.is(clawsItem)) {
                    state.add(new ClawAttachment(anchor), stack.isEnchanted());
                    continue;
                }

                if (drillItem != null && stack.is(drillItem)) {
                    state.add(new DrillFistAttachment(anchor), stack.isEnchanted());
                }

                if (pawsItem != null && stack.is(pawsItem)) {
                    state.add(new OcelotPawsAttachment(anchor), stack.isEnchanted());
                }

                if (calfPropellerItem != null && stack.is(calfPropellerItem)) {
                    state.add(new CalfPropellerAttachment(anchor), stack.isEnchanted());
                }

                if (spurItem != null && stack.is(spurItem)) {
                    state.add(new SpursAttachment(anchor), stack.isEnchanted());
                }

                if (guardianEyeItem != null && stack.is(guardianEyeItem)) {
                    if (crouching) {
                        state.add(new GuardianEyeAttachment(anchor), stack.isEnchanted());
                    }
                }

                if (wardenAntlersItem != null && stack.is(wardenAntlersItem)) {
                    state.add(new WardenAntlersAttachment(anchor), stack.isEnchanted());
                }

                if (neuralProcessorItem != null && stack.is(neuralProcessorItem)) {
                    state.add(new NeuralProcessorAttachment(anchor), stack.isEnchanted());
                }

                if (ripperClawItem != null && stack.is(ripperClawItem)) {
                    state.add(new RipperClawAttachment(anchor), stack.isEnchanted());
                }
            }
        }

        return state;
    }

    private static AttachmentAnchor mapSlotToAnchor(CyberwareSlot slot) {
        if (slot == CyberwareSlot.LARM) return AttachmentAnchor.LEFT_ARM;
        if (slot == CyberwareSlot.RARM) return AttachmentAnchor.RIGHT_ARM;
        if (slot == CyberwareSlot.LLEG) return AttachmentAnchor.LEFT_LEG;
        if (slot == CyberwareSlot.RLEG) return AttachmentAnchor.RIGHT_LEG;
        if (slot == CyberwareSlot.ORGANS) return AttachmentAnchor.BODY;
        if (slot == CyberwareSlot.HEART) return AttachmentAnchor.BODY;
        if (slot == CyberwareSlot.LUNGS) return AttachmentAnchor.BODY;
        if (slot == CyberwareSlot.EYES) return AttachmentAnchor.HEAD;
        if (slot == CyberwareSlot.BRAIN) return AttachmentAnchor.HEAD;
        return null;
    }

    // =========================
    // TRANSFORMS
    // =========================
    private static void applySlimArmOffset(PoseStack pose, AttachmentAnchor anchor, PlayerSkin.Model modelType, boolean outerFace) {
        if (modelType != PlayerSkin.Model.SLIM) return;
        float magnitude = outerFace ? (1.0F / 16.0F) : (0.5F / 16.0F);
        float inwardOffset = anchor == AttachmentAnchor.RIGHT_ARM ? magnitude : -magnitude;
        pose.translate(inwardOffset, 0.0F, 0.0F);
    }

    public static void applyKnuckleClawTransform(PoseStack pose, AttachmentAnchor armAnchor) {
        pose.translate(0.0F, 0.6, 0.0F);
        pose.translate(0.15F, 0.0F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));

        if (armAnchor == AttachmentAnchor.LEFT_ARM) {
            pose.translate(-0.0168F, 0.0F, -0.3F);
            pose.mulPose(Axis.ZP.rotationDegrees(10.0F));
            pose.mulPose(Axis.YP.rotationDegrees(-180.0F));
        } else if (armAnchor == AttachmentAnchor.RIGHT_ARM) {
            pose.translate(0.0172F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(-10.0F));
        }

        pose.scale(1F, 1F, 1F);
    }

    public static void applyDrillFistTransform(PoseStack pose, AttachmentAnchor armAnchor) {
        pose.translate(0.07F, -0.25F, 0.45F);
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        pose.scale(1.15F, 1.15F, 1.15F); // 15% bigger

        if (armAnchor == AttachmentAnchor.LEFT_ARM) {
            pose.translate(-0.02F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
            pose.mulPose(Axis.YP.rotationDegrees(-180.0F));
        } else if (armAnchor == AttachmentAnchor.RIGHT_ARM) {
            pose.translate(0.8F, 0.0F, -0.1F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
        }

        pose.scale(1.1F, 1.1F, 1.1F);
    }

    public static void applyOcelotPawsTransform(PoseStack pose, AttachmentAnchor legAnchor) {
        pose.translate(0.0F, 0.77F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        if (legAnchor == AttachmentAnchor.LEFT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
            pose.mulPose(Axis.YP.rotationDegrees(0.0F));
        } else if (legAnchor == AttachmentAnchor.RIGHT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
        }

        pose.scale(1, 1, 1);
    }

    public static void applyCalfPropellerTransform(PoseStack pose, AttachmentAnchor legAnchor) {
        pose.translate(0.0F, -0.7F, -0.45F);
        pose.mulPose(Axis.XN.rotationDegrees(-25.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        if (legAnchor == AttachmentAnchor.LEFT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
            pose.mulPose(Axis.YP.rotationDegrees(0.0F));
        } else if (legAnchor == AttachmentAnchor.RIGHT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
        }

        pose.scale(1, 1, 1);
    }

    public static void applySpursTransform(PoseStack pose, AttachmentAnchor legAnchor) {
        pose.translate(0.0F, 0.0F, 0.0F);
        pose.mulPose(Axis.XN.rotationDegrees(0.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        if (legAnchor == AttachmentAnchor.LEFT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
            pose.mulPose(Axis.YP.rotationDegrees(0.0F));
        } else if (legAnchor == AttachmentAnchor.RIGHT_LEG) {
            pose.translate(0.0F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
        }

        pose.scale(1, 1, 1);
    }

    public static void applyGuardianEyeTransform(PoseStack pose, AttachmentAnchor headAnchor) {
        pose.translate(0.0F, -0.25F, -0.205F);
        pose.mulPose(Axis.XN.rotationDegrees(0.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        pose.scale(1, 1, 1);
    }

    public static void applyVampyresTransform(PoseStack pose, AttachmentAnchor headAnchor) {
        pose.translate(0.0F, 0.15F, 0.075F);
        pose.mulPose(Axis.XN.rotationDegrees(0.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));
        pose.scale(1.25F, 1.25F, 1.25F);
    }

    public static void applyWardenAntlersTransform(PoseStack pose, AttachmentAnchor headAnchor) {
        pose.translate(0.0F, 0.0F, 0.0F);
        pose.mulPose(Axis.XN.rotationDegrees(0.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        pose.scale(1, 1, 1);
    }

    public static void applyNeuralProcessorTransform(PoseStack pose, AttachmentAnchor headAnchor) {
        pose.translate(0.0F, 0.0F, 0.0F);
        pose.mulPose(Axis.XN.rotationDegrees(0.0F));
        pose.mulPose(Axis.YP.rotationDegrees(0.0F));

        pose.scale(1, 1, 1);
    }

    public static void applyRipperClawTransform(PoseStack pose, AttachmentAnchor armAnchor) {
        pose.translate(0.0F, -0.1F, 0.0F);
        pose.scale(1F, 1F, 1F);

        if (armAnchor == AttachmentAnchor.LEFT_ARM) {
            pose.translate(-0.3F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
            pose.scale(-1.0F, 1.0F, 1.0F);
        } else if (armAnchor == AttachmentAnchor.RIGHT_ARM) {
            pose.translate(0.3F, 0.0F, 0.0F);
            pose.mulPose(Axis.ZP.rotationDegrees(0.0F));
        }

        pose.scale(1F, 1F, 1F);
    }

    public static void applyArcCannonProngsTransform(PoseStack pose, AttachmentAnchor armAnchor) {
        pose.translate(0.0F, -0.1F, 0.0F);

        if (armAnchor == AttachmentAnchor.LEFT_ARM) {
            pose.translate(-0.3F, 0.0F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        } else if (armAnchor == AttachmentAnchor.RIGHT_ARM) {
            pose.translate(0.3F, 0.0F, 0.0F);
        }

        pose.scale(1.0F, 1.0F, 1.0F);
    }

    public static void applyMantisBladeTransform(PoseStack pose, AttachmentAnchor armAnchor) {
        if (armAnchor == AttachmentAnchor.RIGHT_ARM) {
            pose.scale(-1.0F, 1.0F, 1.0F);
        }
    }




    // =========================
    // ATTACHMENTS
    // =========================
    private static final class ClawAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private ClawAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return CLAWS_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return clawsModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySlimArmOffset(poseStack, anchor, modelType, false);
            applyKnuckleClawTransform(poseStack, anchor);
        }
    }

    private static final class DrillFistAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private DrillFistAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return DRILL_FIST_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return drillModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySlimArmOffset(poseStack, anchor, modelType, false);
            applyDrillFistTransform(poseStack, anchor);
        }
    }

    private static final class OcelotPawsAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        // cached each frame from setupPose; avoids relying on Minecraft.getInstance().player
        private @Nullable AbstractClientPlayer renderPlayer;

        private OcelotPawsAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        private CyberwareSlot slotForThisSide() {
            return (anchor == AttachmentAnchor.LEFT_LEG) ? CyberwareSlot.LLEG : CyberwareSlot.RLEG;
        }

        private @Nullable PlayerCyberwareData dataOrNull() {
            Player player = renderPlayer != null ? renderPlayer : Minecraft.getInstance().player;
            if (player == null) return null;

            return PlayerCyberwareData.getForVisual(player, player.registryAccess());
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            PlayerCyberwareData data = dataOrNull();
            if (data == null) return OCELOT_PAWS_TEXTURE;

            Item item = ModItems.LEGUPGRADES_OCELOTPAWS.get();
            CyberwareSlot slot = slotForThisSide();

            return data.isDyed(item, slot) ? OCELOT_PAWS_DYED : OCELOT_PAWS_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return pawsModel();
        }

        @Override
        public int color() {
            PlayerCyberwareData data = dataOrNull();
            if (data == null) return 0xFFFFFFFF;

            Item item = ModItems.LEGUPGRADES_OCELOTPAWS.get();
            CyberwareSlot slot = slotForThisSide();

            if (!data.isDyed(item, slot)) return 0xFFFFFFFF;

            return data.dyeColor(item, slot);
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(
                PoseStack poseStack,
                AbstractClientPlayer player,
                PlayerModel<AbstractClientPlayer> parentModel,
                PlayerSkin.Model modelType,
                float partialTick
        ) {
            this.renderPlayer = player;
            applyOcelotPawsTransform(poseStack, anchor);
        }
    }


    private static final class CalfPropellerAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private CalfPropellerAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return CALF_PROPELLER_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return calfPropellerModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applyCalfPropellerTransform(poseStack, anchor);
        }
    }

    private static final class SpursAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private SpursAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return SPUR_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return spurModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySpursTransform(poseStack, anchor);
        }
    }

    private static final class GuardianEyeAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private GuardianEyeAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return GUARDIAN_EYE_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return guardianEyeModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applyGuardianEyeTransform(poseStack, anchor);
        }
    }

    private static final class WardenAntlersAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private WardenAntlersAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return WARDEN_ANTLERS_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return wardenAntlersModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applyWardenAntlersTransform(poseStack, anchor);
        }
    }

    private static final class NeuralProcessorAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private NeuralProcessorAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return NEURAL_PROCESSOR_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return neuralProcessorModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applyNeuralProcessorTransform(poseStack, anchor);
        }
    }

    private static final class RipperClawAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private RipperClawAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return RIPPER_CLAW_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return ripperClawModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return false;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySlimArmOffset(poseStack, anchor, modelType, true);
            applyRipperClawTransform(poseStack, anchor);
        }
    }

    private static final class ArcCannonAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private ArcCannonAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return ARC_CANNON_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return arcCannonProngsModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return false;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySlimArmOffset(poseStack, anchor, modelType, true);
            applyArcCannonProngsTransform(poseStack, anchor);
        }
    }

    private static final class MantisBladeAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;
        private final CyberwareSlot slot;
        private final int index;
        private final ItemStack stack;
        private final boolean enabled;

        private MantisBladeAttachment(AttachmentAnchor anchor, CyberwareSlot slot, int index, ItemStack stack, boolean enabled) {
            this.anchor = anchor;
            this.slot = slot;
            this.index = index;
            this.stack = stack;
            this.enabled = enabled;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return mantisBladeTextureFor(stack);
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return mantisBladeModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return false;
        }

        @Override
        public void setupPose(PoseStack poseStack, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> parentModel, PlayerSkin.Model modelType, float partialTick) {
            applySlimArmOffset(poseStack, anchor, modelType, true);
            applyMantisBladeTransform(poseStack, anchor);
            MantisBladeRenderAnimation.apply(mantisBladeModel(), player, slot, index, stack.getItem(), enabled, partialTick);
        }
    }

    private static final class VampyresAttachment implements PlayerAttachment {
        private final AttachmentAnchor anchor;

        private VampyresAttachment(AttachmentAnchor anchor) {
            this.anchor = anchor;
        }

        @Override
        public AttachmentAnchor anchor() {
            return anchor;
        }

        @Override
        public ResourceLocation texture(PlayerSkin.Model modelType) {
            return VAMPYRES_TEXTURE;
        }

        @Override
        public Model model(PlayerSkin.Model modelType) {
            return vampyresModel();
        }

        @Override
        public int color() {
            return 0xFFFFFFFF;
        }

        @Override
        public boolean thirdPersonOnly() {
            return true;
        }

        @Override
        public void setupPose(
                PoseStack poseStack,
                AbstractClientPlayer player,
                PlayerModel<AbstractClientPlayer> parentModel,
                PlayerSkin.Model modelType,
                float partialTick
        ) {
            applyVampyresTransform(poseStack, anchor);
        }
    }
}
