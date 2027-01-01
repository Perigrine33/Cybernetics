package com.perigrine3.createcybernetics.expansion.client.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.humanity.DataIntegrityHandler;
import com.perigrine3.createcybernetics.common.humanity.HumanityAttributeModifiers;
import com.perigrine3.createcybernetics.common.surgery.DefaultOrgans;
import com.perigrine3.createcybernetics.expansion.client.ExpansionClientNetworkState;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyRecord;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyStatus;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlockEntity;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleMenu;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Compact Create-steampunk GUI screen for the Cloning Capsule ({@code 368x224}).
 * Clamped safely inside the viewport so it never overlaps the hotbar on GUI Scale 1–4.
 */
public class CloningCapsuleScreen extends AbstractContainerScreen<CloningCapsuleMenu> {

    private static final int COL_FRAME_OUTER = 0xFF1A1C20;
    private static final int COL_FRAME_BG = 0xFF2A2D32;
    private static final int COL_PANEL_BG = 0xFF33373D;
    private static final int COL_PANEL_INNER = 0xFF22252A;
    private static final int COL_BRASS = 0xFFC9A44C;
    private static final int COL_BRASS_DARK = 0xFF7D6124;
    private static final int COL_COPPER = 0xFFB8734A;
    private static final int COL_REDSTONE = 0xFFD93B3B;
    private static final int COL_VAT_TINT = 0x553CA8B8;
    private static final int COL_VAT_BORDER = 0xFF3CA8B8;
    private static final int COL_TEXT_LIGHT = 0xFFEAE6DC;
    private static final int COL_TEXT_MUTED = 0xFFA29E93;
    private static final int COL_SLOT_BG = 0xFF1D2024;
    private static final int COL_SLOT_SELECTED = 0xFF55C6D6;
    private static final int COL_FE_FILL = 0xFFD99B26;
    private static final int COL_GROWTH_FILL = 0xFF38B89E;
    private static final int COL_STATUS_GROWING = 0xFFE0B44A;
    private static final int COL_STATUS_READY = 0xFF4FD17C;
    private static final int COL_STATUS_ACTIVE = 0xFF52C7E8;
    private static final int COL_STATUS_DESTROYED = 0xFFC45555;

    // Compact panel layout inside 368x224 (top panels y=17..133, bottom row y=135..220)
    private static final int LEFT_X = 6;
    private static final int LEFT_W = 116;
    private static final int CENTER_X = 126;
    private static final int CENTER_W = 116;
    private static final int RIGHT_X = 246;
    private static final int RIGHT_W = 116;
    private static final int PANEL_Y = 17;
    private static final int PANEL_H = 116;

    private static final int BOTTOM_PANEL_Y = 135;
    private static final int BOTTOM_PANEL_H = 85;

    private static final int BODY_LIST_Y = PANEL_Y + 11;
    private static final int BODY_ROW_H = 21;
    private static final int BODY_VISIBLE_ROWS = 2;

    private static final int PREVIEW_X = CENTER_X + 6;
    private static final int PREVIEW_Y = PANEL_Y + 11;
    private static final int PREVIEW_W = CENTER_W - 12;
    private static final int PREVIEW_H = 54;

    private static final int TAB_Y = PANEL_Y + 11;
    private static final int TAB_H = 12;
    private static final int TAB_COUNT = 5;
    private static final int IMPLANT_SLOT_SIZE = 16;

    private static final ItemStack REDSTONE_ICON = new ItemStack(Items.REDSTONE);

    private enum ImplantTab {
        HEAD("gui.createcybernetics.clone_capsule.tab.head", CyberwareSlot.BRAIN, CyberwareSlot.EYES),
        TORSO("gui.createcybernetics.clone_capsule.tab.torso", CyberwareSlot.HEART, CyberwareSlot.LUNGS, CyberwareSlot.ORGANS),
        ARMS("gui.createcybernetics.clone_capsule.tab.arms", CyberwareSlot.RARM, CyberwareSlot.LARM),
        LEGS("gui.createcybernetics.clone_capsule.tab.legs", CyberwareSlot.RLEG, CyberwareSlot.LLEG),
        FRAME("gui.createcybernetics.clone_capsule.tab.frame", CyberwareSlot.SKIN, CyberwareSlot.BONE, CyberwareSlot.MUSCLE);

        final String langKey;
        final CyberwareSlot[] slots;

        ImplantTab(String langKey, CyberwareSlot... slots) {
            this.langKey = langKey;
            this.slots = slots;
        }
    }

    private record SlotHitbox(int x, int y, CyberwareSlot slot, int index, ItemStack displayStack, boolean isDefault) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + IMPLANT_SLOT_SIZE && my >= y && my < y + IMPLANT_SLOT_SIZE;
        }
    }

    private EditBox renameBox;
    private Button renameButton;
    private Button respawnButton;
    private Button transferButton;
    private Button growButton;

    @Nullable
    private UUID selectedBodyId;
    private int bodyScrollOffset = 0;
    private ImplantTab activeTab = ImplantTab.TORSO;
    private float previewYaw = 20.0F;
    private boolean draggingPreview = false;

    private int feBarX, feBarY, feBarW, feBarH;
    private final List<SlotHitbox> cachedSlotHitboxes = new ArrayList<>();
    private final Vector3f previewOffset = new Vector3f();
    private final Quaternionf previewSpin = new Quaternionf();

    // Cached static translated strings/components populated in init() to avoid per-frame regex splits & allocations.
    private List<Component> cachedInstallHintLines = List.of();
    private List<Component> cachedEnergyTooltipLines = List.of();
    private Component cachedPosText = Component.empty();
    private @Nullable PlayerCyberwareData cachedCountData;
    private int cachedCountVersion = -1;
    private int cachedImplantCount = 0;

    private static final Component LABEL_PANEL_BODIES = Component.translatable("gui.createcybernetics.clone_capsule.panel.bodies");
    private static final Component LABEL_PANEL_CAPSULE = Component.translatable("gui.createcybernetics.clone_capsule.panel.capsule");
    private static final Component LABEL_PANEL_IMPLANTS = Component.translatable("gui.createcybernetics.clone_capsule.panel.implants");
    private static final Component LABEL_POWER_SLOT = Component.translatable("gui.createcybernetics.clone_capsule.label.power_slot");
    private static final Component LABEL_POWER_HINT = Component.translatable("gui.createcybernetics.clone_capsule.label.power_hint");
    private static final Component LABEL_SIGNAL_ON = Component.translatable("gui.createcybernetics.clone_capsule.label.signal_on");
    private static final Component LABEL_SIGNAL_OFF = Component.translatable("gui.createcybernetics.clone_capsule.label.signal_off");
    private static final Component LABEL_INSTALL_HINT_TITLE = Component.translatable("gui.createcybernetics.clone_capsule.label.install_hint_title");
    private static final Component LABEL_DRAG_ROTATE = Component.translatable("gui.createcybernetics.clone_capsule.label.drag_rotate");
    private static final Component LABEL_EMPTY = Component.translatable("gui.createcybernetics.clone_capsule.label.empty");
    private static final Component STATUS_GROWING = Component.translatable("gui.createcybernetics.clone_capsule.status.growing");
    private static final Component STATUS_READY = Component.translatable("gui.createcybernetics.clone_capsule.status.ready");
    private static final Component STATUS_ACTIVE = Component.translatable("gui.createcybernetics.clone_capsule.status.active");
    private static final Component STATUS_DESTROYED = Component.translatable("gui.createcybernetics.clone_capsule.status.destroyed");

    public CloningCapsuleScreen(CloningCapsuleMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CloningCapsuleMenu.BASE_GUI_WIDTH;
        this.imageHeight = CloningCapsuleMenu.BASE_GUI_HEIGHT;
        this.inventoryLabelX = CloningCapsuleMenu.PLAYER_INV_X;
        this.inventoryLabelY = CloningCapsuleMenu.PLAYER_INV_Y - 9;
    }

    @Override
    protected void init() {
        super.init();
        // Keep GUI safely centered and clamped inside viewport across GUI Scale 1–4.
        this.leftPos = (this.width >= this.imageWidth + 4)
                ? Math.max(2, Math.min(this.leftPos, this.width - this.imageWidth - 2))
                : Math.max(0, (this.width - this.imageWidth) / 2);
        this.topPos = (this.height >= this.imageHeight + 4)
                ? Math.max(2, Math.min(this.topPos, this.height - this.imageHeight - 2))
                : Math.max(0, (this.height - this.imageHeight) / 2);

        int lx = this.leftPos + LEFT_X;
        int cx = this.leftPos + CENTER_X;
        int py = this.topPos + PANEL_Y;

        this.addRenderableWidget(
                Button.builder(Component.literal("x"), btn -> onClose())
                        .bounds(this.leftPos + this.imageWidth - 16, this.topPos + 2, 13, 12)
                        .build()
        );

        this.renameBox = new EditBox(
                this.font,
                lx + 4,
                py + 58,
                LEFT_W - 50,
                13,
                Component.translatable("gui.createcybernetics.clone_capsule.label.name_placeholder")
        );
        this.renameBox.setMaxLength(CloneBodyRecord.MAX_NAME_LENGTH);
        this.renameBox.setHint(Component.translatable("gui.createcybernetics.clone_capsule.label.name_placeholder")
                .withStyle(ChatFormatting.DARK_GRAY));
        this.addRenderableWidget(this.renameBox);

        this.renameButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.rename"), btn -> onRenameClicked())
                        .bounds(lx + LEFT_W - 44, py + 57, 40, 15)
                        .tooltip(Tooltip.create(Component.translatable("gui.createcybernetics.clone_capsule.btn.rename")))
                        .build()
        );

        this.respawnButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.respawn"), btn -> onRespawnClicked())
                        .bounds(lx + 4, py + 75, LEFT_W - 8, 16)
                        .tooltip(Tooltip.create(Component.translatable("gui.createcybernetics.clone_capsule.tooltip.respawn")))
                        .build()
        );

        this.transferButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.transfer"), btn -> onTransferClicked())
                        .bounds(lx + 4, py + 94, LEFT_W - 8, 17)
                        .tooltip(Tooltip.create(Component.translatable("gui.createcybernetics.clone_capsule.tooltip.transfer")))
                        .build()
        );

        this.growButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.grow"), btn -> onGrowClicked())
                        .bounds(cx + 6, py + 94, CENTER_W - 12, 17)
                        .tooltip(Tooltip.create(Component.translatable("gui.createcybernetics.clone_capsule.tooltip.grow")))
                        .build()
        );

        BlockPos pos = this.menu.getCapsulePos();
        this.cachedPosText = Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());

        String rawHint = Component.translatable("gui.createcybernetics.clone_capsule.label.install_hint").getString();
        String[] hintSplit = rawHint.split("\n");
        List<Component> hintLines = new ArrayList<>(hintSplit.length);
        for (String line : hintSplit) {
            hintLines.add(Component.literal(this.font.plainSubstrByWidth(line, 130)));
        }
        this.cachedInstallHintLines = hintLines;

        String rawEnergy = Component.translatable("gui.createcybernetics.clone_capsule.tooltip.energy").getString();
        String[] energySplit = rawEnergy.split("\n");
        List<Component> energyLines = new ArrayList<>(energySplit.length);
        for (String line : energySplit) {
            energyLines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
        this.cachedEnergyTooltipLines = energyLines;

        ensureSelectionValid();
        updateWidgetStates();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        ensureSelectionValid();
        updateWidgetStates();
    }

    private void onRenameClicked() {
        UUID target = this.selectedBodyId;
        String text = this.renameBox.getValue().trim();
        if (target == null || text.isEmpty()) {
            return;
        }
        this.menu.renameBody(target, text);
    }

    private void onRespawnClicked() {
        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        if (selected == null || selected.status() != CloneBodyStatus.READY) {
            return;
        }
        this.menu.setRespawnClone(selected.bodyId());
    }

    private void onTransferClicked() {
        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        if (selected == null || selected.status() != CloneBodyStatus.READY) {
            return;
        }
        this.menu.transferToBody(selected.bodyId());
    }

    private void onGrowClicked() {
        if (!isCapsuleEmpty()) {
            return;
        }
        String name = this.renameBox.getValue().trim();
        this.menu.startGrowth(name.isEmpty() ? null : name);
    }

    private void ensureSelectionValid() {
        List<ExpansionPayloads.CloneBodyEntry> bodies = ExpansionClientNetworkState.getCloneBodies();
        if (bodies.isEmpty()) {
            this.selectedBodyId = null;
            this.bodyScrollOffset = 0;
            return;
        }
        if (this.selectedBodyId != null) {
            for (ExpansionPayloads.CloneBodyEntry b : bodies) {
                if (b.bodyId().equals(this.selectedBodyId)) {
                    clampBodyScroll(bodies.size());
                    return;
                }
            }
        }
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        if (be != null && be.getStoredBodyId() != null) {
            this.selectedBodyId = be.getStoredBodyId();
        } else {
            this.selectedBodyId = bodies.get(0).bodyId();
        }
        clampBodyScroll(bodies.size());
    }

    private void clampBodyScroll(int total) {
        int maxScroll = Math.max(0, total - BODY_VISIBLE_ROWS);
        this.bodyScrollOffset = Mth.clamp(this.bodyScrollOffset, 0, maxScroll);
    }

    private @Nullable ExpansionPayloads.CloneBodyEntry getSelectedBody() {
        if (this.selectedBodyId == null) {
            return null;
        }
        for (ExpansionPayloads.CloneBodyEntry entry : ExpansionClientNetworkState.getCloneBodies()) {
            if (entry.bodyId().equals(this.selectedBodyId)) {
                return entry;
            }
        }
        return null;
    }

    private boolean isCapsuleEmpty() {
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        if (be == null || be.getStoredBodyId() == null) {
            return true;
        }
        for (ExpansionPayloads.CloneBodyEntry entry : ExpansionClientNetworkState.getCloneBodies()) {
            if (entry.bodyId().equals(be.getStoredBodyId())) {
                return entry.status() == CloneBodyStatus.DESTROYED;
            }
        }
        return false;
    }

    private void updateWidgetStates() {
        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        boolean isReady = selected != null && selected.status() == CloneBodyStatus.READY;
        boolean canRename = selected != null && selected.status() != CloneBodyStatus.DESTROYED;
        this.renameButton.active = canRename && !this.renameBox.getValue().trim().isEmpty();
        this.respawnButton.active = isReady;
        this.transferButton.active = isReady;
        this.growButton.active = isCapsuleEmpty();

        UUID preferred = ExpansionClientNetworkState.getPreferredRespawnBodyId();
        boolean isPreferred = selected != null && selected.bodyId().equals(preferred);
        this.respawnButton.setMessage(Component.translatable(
                isPreferred
                        ? "gui.createcybernetics.clone_capsule.btn.respawn_selected"
                        : "gui.createcybernetics.clone_capsule.btn.respawn"
        ));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int ox = this.leftPos;
        int oy = this.topPos;

        // Outer Create-steampunk chassis
        drawPanelBox(g, ox, oy, this.imageWidth, this.imageHeight, COL_FRAME_OUTER, COL_FRAME_BG, COL_BRASS_DARK);
        g.fill(ox + 2, oy + 2, ox + this.imageWidth - 2, oy + 14, 0xFF23262B);
        g.fill(ox + 2, oy + 14, ox + this.imageWidth - 2, oy + 15, COL_BRASS);
        drawCornerRivets(g, ox + 3, oy + 3, this.imageWidth - 6, this.imageHeight - 6, COL_BRASS);

        // 3 compact top panels
        drawPanelBox(g, ox + LEFT_X, oy + PANEL_Y, LEFT_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_COPPER);
        drawPanelBox(g, ox + CENTER_X, oy + PANEL_Y, CENTER_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_BRASS);
        drawPanelBox(g, ox + RIGHT_X, oy + PANEL_Y, RIGHT_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_COPPER);

        // Player inventory backdrop & slot wells (aligned with flanking bottom panels at y=135..220)
        drawPanelBox(g, ox + CloningCapsuleMenu.PLAYER_INV_X - 4, oy + BOTTOM_PANEL_Y,
                CloningCapsuleMenu.PLAYER_INV_WIDTH + 8, BOTTOM_PANEL_H, COL_FRAME_OUTER, COL_PANEL_INNER, COL_BRASS_DARK);

        // Power slot panel (left of player inventory)
        renderPowerSlotPanel(g, ox, oy);

        // Player & power slot wells
        for (Slot slot : this.menu.slots) {
            int sx = ox + slot.x - 1;
            int sy = oy + slot.y - 1;
            boolean isPower = slot.index == CloningCapsuleMenu.POWER_SLOT_INDEX;
            g.fill(sx, sy, sx + 18, sy + 18, isPower ? COL_REDSTONE : COL_BRASS_DARK);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_BG);
            if (isPower && !slot.hasItem()) {
                g.renderFakeItem(REDSTONE_ICON, sx + 1, sy + 1);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x991D2024);
            }
        }

        // Right flank hint box (right of player inventory)
        renderRightHintBox(g, ox, oy);

        renderLeftPanel(g, ox, oy, mouseX, mouseY);
        renderCenterPanel(g, ox, oy);
        renderRightPanel(g, ox, oy, mouseX, mouseY);
    }

    private void renderPowerSlotPanel(GuiGraphics g, int ox, int oy) {
        int px = ox + LEFT_X;
        int py = oy + BOTTOM_PANEL_Y;
        drawPanelBox(g, px, py, 91, BOTTOM_PANEL_H, COL_FRAME_OUTER, COL_PANEL_INNER, COL_COPPER);
        drawScaledText(g, LABEL_POWER_SLOT, px + 4, py + 5, COL_REDSTONE, 0.70F);
        drawScaledText(g, LABEL_POWER_HINT, px + 4, py + 16, COL_TEXT_MUTED, 0.58F);

        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        boolean sig = be != null && be.isRedstoneSignalPowered();
        drawScaledText(g, sig ? LABEL_SIGNAL_ON : LABEL_SIGNAL_OFF,
                px + 4, py + 60, sig ? COL_STATUS_READY : COL_TEXT_MUTED, 0.60F);

        drawScaledText(g, this.cachedPosText, px + 4, py + 71, COL_TEXT_MUTED, 0.58F);
    }

    private void renderRightHintBox(GuiGraphics g, int ox, int oy) {
        int rx = ox + 271;
        int ry = oy + BOTTOM_PANEL_Y;
        drawPanelBox(g, rx, ry, 91, BOTTOM_PANEL_H, COL_FRAME_OUTER, COL_PANEL_INNER, COL_BRASS_DARK);
        drawScaledText(g, LABEL_INSTALL_HINT_TITLE, rx + 4, ry + 5, COL_BRASS, 0.68F);
        int lineY = ry + 16;
        for (int i = 0, n = this.cachedInstallHintLines.size(); i < n; i++) {
            drawScaledText(g, this.cachedInstallHintLines.get(i), rx + 4, lineY, COL_TEXT_MUTED, 0.60F);
            lineY += 8;
        }
        drawScaledText(g, LABEL_DRAG_ROTATE, rx + 4, ry + 71, COL_VAT_BORDER, 0.58F);
    }

    private void renderLeftPanel(GuiGraphics g, int ox, int oy, int mouseX, int mouseY) {
        int px = ox + LEFT_X;
        int py = oy + PANEL_Y;

        drawScaledText(g, LABEL_PANEL_BODIES, px + 4, py + 3, COL_BRASS, 0.72F);

        List<ExpansionPayloads.CloneBodyEntry> bodies = ExpansionClientNetworkState.getCloneBodies();
        int listX = px + 3;
        int listY = oy + BODY_LIST_Y;
        int listW = LEFT_W - 6;
        int listH = BODY_VISIBLE_ROWS * BODY_ROW_H + 1;
        g.fill(listX, listY, listX + listW, listY + listH, COL_PANEL_INNER);

        if (bodies.isEmpty()) {
            drawScaledText(g, LABEL_EMPTY, listX + 5, listY + 8, COL_TEXT_MUTED, 0.70F);
            return;
        }

        UUID preferredId = ExpansionClientNetworkState.getPreferredRespawnBodyId();
        for (int row = 0; row < BODY_VISIBLE_ROWS; row++) {
            int idx = this.bodyScrollOffset + row;
            if (idx >= bodies.size()) {
                break;
            }
            ExpansionPayloads.CloneBodyEntry entry = bodies.get(idx);
            int ry = listY + row * BODY_ROW_H + 1;
            boolean selected = entry.bodyId().equals(this.selectedBodyId);
            boolean isRespawn = entry.bodyId().equals(preferredId);
            boolean hovered = mouseX >= listX + 1 && mouseX < listX + listW - 1
                    && mouseY >= ry && mouseY < ry + BODY_ROW_H - 1;

            int rowBg = selected ? 0xFF394B54 : (hovered ? 0xFF34383F : 0xFF282B30);
            int border = isRespawn ? COL_BRASS : (selected ? COL_VAT_BORDER : 0xFF1D2024);
            g.fill(listX + 1, ry, listX + listW - 1, ry + BODY_ROW_H - 1, border);
            g.fill(listX + 2, ry + 1, listX + listW - 2, ry + BODY_ROW_H - 2, rowBg);

            String statusText = this.font.plainSubstrByWidth(getStatusComponent(entry.status()).getString(), 68);
            int statusW = Math.round(this.font.width(statusText) * 0.54F);
            int statusX = listX + listW - 4 - statusW;
            drawScaledText(g, Component.literal(statusText),
                    statusX, ry + 2, statusColor(entry.status()), 0.54F);

            String prefix = isRespawn ? "★ " : "";
            int maxNameRawW = Math.max(24, (int) ((statusX - (listX + 4) - 2) / 0.68F));
            String name = this.font.plainSubstrByWidth(prefix + entry.customName(), maxNameRawW);
            int nameColor = isRespawn ? COL_BRASS : (entry.status() == CloneBodyStatus.DESTROYED ? COL_TEXT_MUTED : COL_TEXT_LIGHT);
            drawScaledText(g, Component.literal(name), listX + 4, ry + 2, nameColor, 0.68F);

            String dimShort = shortenDimension(entry.dimensionId());
            String loc = entry.hasCapsulePos()
                    ? dimShort + " " + entry.capsulePos().getX() + "," + entry.capsulePos().getY() + "," + entry.capsulePos().getZ()
                    : dimShort;
            drawScaledText(g, Component.literal(this.font.plainSubstrByWidth(loc, 108)),
                    listX + 4, ry + 10, COL_TEXT_MUTED, 0.58F);

            if (entry.status() == CloneBodyStatus.GROWING) {
                int barX = listX + 4;
                int barY = ry + BODY_ROW_H - 4;
                int barW = listW - 8;
                g.fill(barX, barY, barX + barW, barY + 2, 0xFF141619);
                int fillW = (int) (barW * (Mth.clamp(entry.growthProgress(), 0, 100) / 100.0F));
                g.fill(barX, barY, barX + fillW, barY + 2, COL_GROWTH_FILL);
            }
        }

        if (bodies.size() > BODY_VISIBLE_ROWS) {
            int trackX = listX + listW - 2;
            int maxScroll = bodies.size() - BODY_VISIBLE_ROWS;
            int thumbH = Math.max(8, (listH * BODY_VISIBLE_ROWS) / bodies.size());
            int thumbY = listY + (int) (((listH - thumbH) * (float) this.bodyScrollOffset) / maxScroll);
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, COL_BRASS);
        }
    }

    private void renderCenterPanel(GuiGraphics g, int ox, int oy) {
        int px = ox + CENTER_X;
        int py = oy + PANEL_Y;
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();

        drawScaledText(g, LABEL_PANEL_CAPSULE, px + 4, py + 3, COL_BRASS, 0.72F);

        int vx = ox + PREVIEW_X;
        int vy = oy + PREVIEW_Y;
        g.fill(vx, vy, vx + PREVIEW_W, vy + PREVIEW_H, COL_VAT_BORDER);
        g.fill(vx + 1, vy + 1, vx + PREVIEW_W - 1, vy + PREVIEW_H - 1, 0xFF162830);
        g.fill(vx + 1, vy + 1, vx + PREVIEW_W - 1, vy + PREVIEW_H - 1, COL_VAT_TINT);

        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            g.enableScissor(vx + 1, vy + 1, vx + PREVIEW_W - 1, vy + PREVIEW_H - 1);
            try {
                renderRotatingPlayerPreview(g, vx + PREVIEW_W / 2, vy + PREVIEW_H - 5, 22, player);
            } finally {
                g.disableScissor();
            }
        }

        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        if (selected != null) {
            String badge = selected.customName() + " [" + getStatusComponent(selected.status()).getString() + "]";
            drawScaledText(g, Component.literal(this.font.plainSubstrByWidth(badge, 130)),
                    vx + 3, vy + 2, statusColor(selected.status()), 0.58F);
        } else if (isCapsuleEmpty()) {
            drawScaledText(g, LABEL_EMPTY, vx + 3, vy + 2, COL_TEXT_MUTED, 0.62F);
        }

        // FE energy bar (bounds saved for hover tooltip)
        int energy = be != null ? be.getEnergyStored() : (selected != null ? selected.energyStored() : 0);
        int maxEnergy = Math.max(1, be != null ? be.getEnergyCapacity() : (selected != null ? selected.energyCapacity() : 1));
        this.feBarX = px + 6;
        this.feBarY = vy + PREVIEW_H + 3;
        this.feBarW = CENTER_W - 12;
        this.feBarH = 8;
        drawProgressBar(g, this.feBarX, this.feBarY, this.feBarW, this.feBarH, energy / (float) maxEnergy, COL_FE_FILL);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.fe", energy, maxEnergy),
                this.feBarX + 2, this.feBarY + 1, COL_TEXT_LIGHT, 0.58F);

        // Growth bar
        int growth = be != null && be.getStoredBodyId() != null
                ? be.getGrowthProgress()
                : (selected != null ? selected.growthProgress() : 0);
        int grBarY = this.feBarY + 10;
        drawProgressBar(g, px + 6, grBarY, CENTER_W - 12, 8, growth / 100.0F, COL_GROWTH_FILL);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.growth", growth),
                px + 8, grBarY + 1, COL_TEXT_LIGHT, 0.58F);

        // Kinetic RPM (optional Create soft-compat bonus)
        float rpm = be != null ? be.getLastKineticRpm() : (selected != null ? selected.kineticRpm() : 0.0F);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.rpm", Integer.toString(Math.round(rpm))),
                px + 6, grBarY + 9, rpm > 0.0F ? COL_STATUS_READY : COL_TEXT_MUTED, 0.54F);
    }

    private void renderRotatingPlayerPreview(GuiGraphics g, int cx, int feetY, int scale, LocalPlayer player) {
        float prevBodyRot = player.yBodyRot;
        float prevBodyRotO = player.yBodyRotO;
        float prevHeadRot = player.yHeadRot;
        float prevHeadRotO = player.yHeadRotO;
        float prevYaw = player.getYRot();
        float prevYawO = player.yRotO;
        float prevPitch = player.getXRot();
        float prevPitchO = player.xRotO;

        try {
            player.yBodyRot = player.yBodyRotO = 180.0F;
            player.yHeadRot = player.yHeadRotO = 180.0F;
            player.setYRot(180.0F);
            player.yRotO = 180.0F;
            player.setXRot(0.0F);
            player.xRotO = 0.0F;

            this.previewSpin.identity()
                    .rotateZ((float) Math.PI)
                    .rotateY((float) Math.toRadians(this.previewYaw));

            InventoryScreen.renderEntityInInventory(
                    g, cx, feetY, scale, this.previewOffset, this.previewSpin, null, player
            );
        } finally {
            player.yBodyRot = prevBodyRot;
            player.yBodyRotO = prevBodyRotO;
            player.yHeadRot = prevHeadRot;
            player.yHeadRotO = prevHeadRotO;
            player.setYRot(prevYaw);
            player.yRotO = prevYawO;
            player.setXRot(prevPitch);
            player.xRotO = prevPitchO;
        }
    }

    private void renderRightPanel(GuiGraphics g, int ox, int oy, int mouseX, int mouseY) {
        int px = ox + RIGHT_X;
        int py = oy + PANEL_Y;

        drawScaledText(g, LABEL_PANEL_IMPLANTS, px + 4, py + 3, COL_BRASS, 0.72F);

        int tabW = (RIGHT_W - 6) / TAB_COUNT;
        int tx = px + 3;
        int ty = oy + TAB_Y;
        for (ImplantTab tab : ImplantTab.values()) {
            boolean selected = tab == this.activeTab;
            int bg = selected ? 0xFF47505A : 0xFF23262B;
            int border = selected ? COL_BRASS : COL_BRASS_DARK;
            g.fill(tx, ty, tx + tabW - 1, ty + TAB_H, border);
            g.fill(tx + 1, ty + 1, tx + tabW - 2, ty + TAB_H - (selected ? 0 : 1), bg);
            String shortLabel = this.font.plainSubstrByWidth(Component.translatable(tab.langKey).getString(), (tabW - 3) * 2);
            int labelScaledW = Math.round(this.font.width(shortLabel) * 0.50F);
            int labelX = tx + Math.max(2, (tabW - 1 - labelScaledW) / 2);
            drawScaledText(g, Component.literal(shortLabel), labelX, ty + 3, selected ? COL_TEXT_LIGHT : COL_TEXT_MUTED, 0.50F);
            tx += tabW;
        }

        this.cachedSlotHitboxes.clear();
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        PlayerCyberwareData cwData = be != null ? be.getBodyCyberwareData() : null;

        int gridX = px + 5;
        int curY = ty + TAB_H + 3;
        int innerBottom = py + PANEL_H - 14;
        g.fill(px + 3, ty + TAB_H + 1, px + RIGHT_W - 3, innerBottom, COL_PANEL_INNER);

        if (cwData == null) {
            drawScaledText(g, LABEL_EMPTY, gridX + 2, curY + 6, COL_TEXT_MUTED, 0.68F);
            return;
        }

        ItemStack carried = this.menu.getCarried();
        for (CyberwareSlot slotType : this.activeTab.slots) {
            drawScaledText(g, Component.literal(slotType.name()), gridX, curY, COL_COPPER, 0.54F);
            curY += 6;
            int maxCols = Math.min(6, slotType.size);
            for (int i = 0; i < slotType.size; i++) {
                int col = i % maxCols;
                int row = i / maxCols;
                int sx = gridX + col * (IMPLANT_SLOT_SIZE + 1);
                int sy = curY + row * (IMPLANT_SLOT_SIZE + 1);

                InstalledCyberware installed = cwData.get(slotType, i);
                ItemStack display = (installed != null && installed.getItem() != null)
                        ? installed.getItem()
                        : ItemStack.EMPTY;
                ItemStack def = DefaultOrgans.get(slotType, i);
                boolean isDefault = !display.isEmpty() && def != null && !def.isEmpty() && display.is(def.getItem());

                boolean hovered = mouseX >= sx && mouseX < sx + IMPLANT_SLOT_SIZE
                        && mouseY >= sy && mouseY < sy + IMPLANT_SLOT_SIZE;
                boolean compatCarried = !carried.isEmpty()
                        && carried.getItem() instanceof ICyberwareItem cw
                        && cw.supportsSlot(carried, slotType);

                int border = hovered ? COL_SLOT_SELECTED
                        : (compatCarried ? COL_STATUS_READY
                        : (isDefault ? COL_BRASS_DARK : (display.isEmpty() ? 0xFF2D3138 : COL_BRASS)));
                g.fill(sx, sy, sx + IMPLANT_SLOT_SIZE, sy + IMPLANT_SLOT_SIZE, border);
                g.fill(sx + 1, sy + 1, sx + IMPLANT_SLOT_SIZE - 1, sy + IMPLANT_SLOT_SIZE - 1, COL_SLOT_BG);

                if (!display.isEmpty()) {
                    g.pose().pushPose();
                    g.pose().translate(sx + 1, sy + 1, 0);
                    g.pose().scale(0.875F, 0.875F, 1.0F);
                    g.renderItem(display, 0, 0);
                    g.pose().popPose();
                }

                this.cachedSlotHitboxes.add(new SlotHitbox(sx, sy, slotType, i, display, isDefault));
            }
            int rowsUsed = (slotType.size + maxCols - 1) / maxCols;
            curY += rowsUsed * (IMPLANT_SLOT_SIZE + 1) + 2;
        }

        int sumY = py + PANEL_H - 11;
        boolean usingDataIntegrity = DataIntegrityHandler.hasCerebralProcessingUnit(cwData);
        int maxVitality = Math.max(1, HumanityAttributeModifiers.getConfiguredBaseHumanity());
        int vitality = usingDataIntegrity ? cwData.getDataIntegrity() : cwData.getHumanity();
        float vitalityPct = Mth.clamp(vitality / (float) maxVitality, 0.0F, 1.0F);
        int vitalityColor = usingDataIntegrity
                ? (vitalityPct > 0.66F ? 0xFF218CFF : (vitalityPct > 0.25F ? 0xFFFFAA00 : 0xFFFF4444))
                : (vitalityPct > 0.66F ? COL_STATUS_READY : (vitalityPct > 0.25F ? COL_STATUS_GROWING : 0xFFFF4444));
        String vitalityKey = usingDataIntegrity
                ? "gui.createcybernetics.clone_capsule.label.data_integrity"
                : "gui.createcybernetics.clone_capsule.label.humanity";
        int implantCount = countInstalledImplants(cwData);
        String countText = Component.translatable("gui.createcybernetics.clone_capsule.label.implants_count", implantCount).getString();
        int countScaledW = Math.round(this.font.width(countText) * 0.54F);
        int countX = px + RIGHT_W - 4 - countScaledW;
        String vitalityText = this.font.plainSubstrByWidth(
                Component.translatable(vitalityKey, vitality).getString(),
                Math.max(24, (int) ((countX - (px + 5) - 3) / 0.56F))
        );
        drawScaledText(g, Component.literal(vitalityText), px + 5, sumY, vitalityColor, 0.56F);
        drawScaledText(g, Component.literal(countText), countX, sumY, COL_TEXT_MUTED, 0.54F);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        drawScaledText(g, this.title, 7, 4, COL_BRASS, 0.88F);
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        String ownerName = (be != null && be.getOwnerName() != null && !be.getOwnerName().isBlank())
                ? be.getOwnerName()
                : null;
        if (ownerName != null) {
            int titleEnd = 7 + Math.round(this.font.width(this.title) * 0.88F) + 8;
            int maxOwnerScaledW = Math.max(40, (this.imageWidth - 22) - titleEnd);
            String ownerText = this.font.plainSubstrByWidth(
                    Component.translatable("gui.createcybernetics.clone_capsule.label.owner", ownerName).getString(),
                    (int) (maxOwnerScaledW / 0.68F)
            );
            int ownerX = this.imageWidth - 22 - Math.round(this.font.width(ownerText) * 0.68F);
            drawScaledText(g, Component.literal(ownerText), ownerX, 5, COL_TEXT_MUTED, 0.68F);
        }
        drawScaledText(g, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_TEXT_MUTED, 0.78F);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        renderCustomTooltips(g, mouseX, mouseY);
    }

    private void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        // FE bar tooltip describing redstone / cable / Create SU power sources
        if (mouseX >= this.feBarX && mouseX < this.feBarX + this.feBarW
                && mouseY >= this.feBarY && mouseY < this.feBarY + this.feBarH) {
            g.renderComponentTooltip(this.font, this.cachedEnergyTooltipLines, mouseX, mouseY);
            return;
        }

        // Implant slot tooltips (unified Stage 3 item tooltips + drag/Shift hint)
        for (SlotHitbox box : this.cachedSlotHitboxes) {
            if (box.contains(mouseX, mouseY)) {
                if (!box.displayStack().isEmpty()) {
                    g.renderTooltip(this.font, box.displayStack(), mouseX, mouseY);
                } else {
                    g.renderComponentTooltip(
                            this.font,
                            List.of(
                                    Component.literal(box.slot().name() + " #" + (box.index() + 1)).withStyle(ChatFormatting.GOLD),
                                    Component.translatable("gui.createcybernetics.clone_capsule.tooltip.slot_drop").withStyle(ChatFormatting.GRAY)
                            ),
                            mouseX,
                            mouseY
                    );
                }
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int ox = this.leftPos;
        int oy = this.topPos;

        // 3D preview dragging
        int vx = ox + PREVIEW_X;
        int vy = oy + PREVIEW_Y;
        if (button == 0 && mouseX >= vx && mouseX < vx + PREVIEW_W && mouseY >= vy && mouseY < vy + PREVIEW_H) {
            this.draggingPreview = true;
            return true;
        }

        // Body list selection
        List<ExpansionPayloads.CloneBodyEntry> bodies = ExpansionClientNetworkState.getCloneBodies();
        int listX = ox + LEFT_X + 3;
        int listY = oy + BODY_LIST_Y;
        int listW = LEFT_W - 6;
        if (button == 0 && mouseX >= listX && mouseX < listX + listW
                && mouseY >= listY && mouseY < listY + BODY_VISIBLE_ROWS * BODY_ROW_H) {
            int row = (int) ((mouseY - listY) / BODY_ROW_H);
            int idx = this.bodyScrollOffset + row;
            if (idx >= 0 && idx < bodies.size()) {
                ExpansionPayloads.CloneBodyEntry picked = bodies.get(idx);
                this.selectedBodyId = picked.bodyId();
                this.renameBox.setValue(picked.customName());
                updateWidgetStates();
                return true;
            }
        }

        // Implant category tabs
        int tx = ox + RIGHT_X + 3;
        int ty = oy + TAB_Y;
        int tabW = (RIGHT_W - 6) / TAB_COUNT;
        if (button == 0 && mouseY >= ty && mouseY < ty + TAB_H) {
            for (ImplantTab tab : ImplantTab.values()) {
                if (mouseX >= tx && mouseX < tx + tabW) {
                    this.activeTab = tab;
                    return true;
                }
                tx += tabW;
            }
        }

        // Implant slot interactions (Drag & Drop carried item, click to pick up, Shift+click to inventory)
        if (button == 0 || button == 1) {
            ItemStack carried = this.menu.getCarried();
            for (SlotHitbox box : this.cachedSlotHitboxes) {
                if (box.contains(mouseX, mouseY)) {
                    if (!carried.isEmpty() && carried.getItem() instanceof ICyberwareItem) {
                        this.menu.installCarriedImplant(box.slot(), box.index());
                        return true;
                    }
                    if (!box.displayStack().isEmpty() && !box.isDefault()) {
                        boolean toCursor = carried.isEmpty() && !Screen.hasShiftDown();
                        this.menu.removeImplant(box.slot(), box.index(), toCursor);
                        return true;
                    }
                    return true;
                }
            }

            // Dropping a carried implant anywhere on the right implants panel auto-picks the best slot.
            int rx = ox + RIGHT_X + 3;
            int ry = oy + TAB_Y + TAB_H + 1;
            if (!carried.isEmpty()
                    && carried.getItem() instanceof ICyberwareItem
                    && mouseX >= rx && mouseX < rx + RIGHT_W - 6
                    && mouseY >= ry && mouseY < oy + PANEL_Y + PANEL_H - 14) {
                this.menu.installCarriedImplant(null, -1);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.draggingPreview && button == 0) {
            this.previewYaw += (float) dragX * 2.2F;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && this.draggingPreview) {
            this.draggingPreview = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int listX = this.leftPos + LEFT_X;
        int listY = this.topPos + BODY_LIST_Y;
        if (mouseX >= listX && mouseX < listX + LEFT_W
                && mouseY >= listY && mouseY < listY + BODY_VISIBLE_ROWS * BODY_ROW_H + 8) {
            List<ExpansionPayloads.CloneBodyEntry> bodies = ExpansionClientNetworkState.getCloneBodies();
            if (bodies.size() > BODY_VISIBLE_ROWS) {
                this.bodyScrollOffset += scrollY > 0 ? -1 : 1;
                clampBodyScroll(bodies.size());
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.renameBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.renameBox.setFocused(false);
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                onRenameClicked();
                this.renameBox.setFocused(false);
                return true;
            }
            return this.renameBox.keyPressed(keyCode, scanCode, modifiers) || true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void drawScaledText(GuiGraphics g, Component text, int x, int y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1.0F);
        g.drawString(this.font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private static void drawProgressBar(GuiGraphics g, int x, int y, int w, int h, float pct, int fillColor) {
        float clamped = Mth.clamp(pct, 0.0F, 1.0F);
        g.fill(x, y, x + w, y + h, COL_FRAME_OUTER);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1A1D21);
        int fillW = (int) ((w - 2) * clamped);
        if (fillW > 0) {
            g.fill(x + 1, y + 1, x + 1 + fillW, y + h - 1, fillColor);
        }
    }

    private static void drawPanelBox(GuiGraphics g, int x, int y, int w, int h, int outer, int bg, int border) {
        g.fill(x, y, x + w, y + h, outer);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, border);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, bg);
    }

    private static void drawCornerRivets(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + 2, y + 2, color);
        g.fill(x + w - 2, y, x + w, y + 2, color);
        g.fill(x, y + h - 2, x + 2, y + h, color);
        g.fill(x + w - 2, y + h - 2, x + w, y + h, color);
    }

    private int countInstalledImplants(PlayerCyberwareData cwData) {
        int ver = cwData.getLoadoutVersion();
        if (this.cachedCountData == cwData && this.cachedCountVersion == ver) {
            return this.cachedImplantCount;
        }
        int count = 0;
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            for (int i = 0; i < slot.size; i++) {
                InstalledCyberware installed = cwData.get(slot, i);
                if (installed != null && installed.getItem() != null && !installed.getItem().isEmpty()) {
                    count++;
                }
            }
        }
        this.cachedCountData = cwData;
        this.cachedCountVersion = ver;
        this.cachedImplantCount = count;
        return count;
    }

    private static Component getStatusComponent(CloneBodyStatus status) {
        return switch (status) {
            case GROWING -> STATUS_GROWING;
            case READY -> STATUS_READY;
            case ACTIVE -> STATUS_ACTIVE;
            case DESTROYED -> STATUS_DESTROYED;
        };
    }

    private static int statusColor(CloneBodyStatus status) {
        return switch (status) {
            case GROWING -> COL_STATUS_GROWING;
            case READY -> COL_STATUS_READY;
            case ACTIVE -> COL_STATUS_ACTIVE;
            case DESTROYED -> COL_STATUS_DESTROYED;
        };
    }

    private static String shortenDimension(String dimId) {
        if (dimId == null || dimId.isEmpty()) {
            return "?";
        }
        int colon = dimId.indexOf(':');
        return colon >= 0 ? dimId.substring(colon + 1) : dimId;
    }
}
