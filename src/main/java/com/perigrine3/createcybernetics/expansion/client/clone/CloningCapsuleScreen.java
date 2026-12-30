package com.perigrine3.createcybernetics.expansion.client.clone;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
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
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Create-steampunk GUI screen for the Cloning Capsule.
 *
 * <p>Three-panel layout above the standard player inventory:
 * <ul>
 *   <li><b>Left:</b> Scrollable list of registered clone bodies, rename box, and transfer button.</li>
 *   <li><b>Center:</b> Capsule FE / kinetic RPM / growth gauges, grow button, and draggable 3D body preview.</li>
 *   <li><b>Right:</b> Categorized cyberware preload slots (Head, Torso, Arms, Legs, Frame) with unified tooltips,
 *       Humanity, and energy balance summary.</li>
 * </ul>
 */
public class CloningCapsuleScreen extends AbstractContainerScreen<CloningCapsuleMenu> {

    // Create-steampunk palette
    private static final int COL_FRAME_OUTER = 0xFF1A1C20;
    private static final int COL_FRAME_BG = 0xFF2A2D32;
    private static final int COL_PANEL_BG = 0xFF33373D;
    private static final int COL_PANEL_INNER = 0xFF22252A;
    private static final int COL_BRASS = 0xFFC9A44C;
    private static final int COL_BRASS_DARK = 0xFF7D6124;
    private static final int COL_COPPER = 0xFFB8734A;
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

    // Panel layout (relative to leftPos, topPos inside 368x236)
    private static final int LEFT_X = 6;
    private static final int LEFT_W = 112;
    private static final int CENTER_X = 123;
    private static final int CENTER_W = 122;
    private static final int RIGHT_X = 250;
    private static final int RIGHT_W = 112;
    private static final int PANEL_Y = 20;
    private static final int PANEL_H = 130;

    // Body list metrics inside left panel
    private static final int BODY_LIST_Y = PANEL_Y + 13;
    private static final int BODY_ROW_H = 26;
    private static final int BODY_VISIBLE_ROWS = 3;

    // 3D preview box inside center panel
    private static final int PREVIEW_X = CENTER_X + 6;
    private static final int PREVIEW_Y = PANEL_Y + 13;
    private static final int PREVIEW_W = CENTER_W - 12;
    private static final int PREVIEW_H = 62;

    // Implant category tabs inside right panel
    private static final int TAB_Y = PANEL_Y + 12;
    private static final int TAB_H = 13;
    private static final int TAB_COUNT = 5;
    private static final int IMPLANT_SLOT_SIZE = 18;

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
    private Button transferButton;
    private Button growButton;
    private Button closeButton;

    @Nullable
    private UUID selectedBodyId;
    private int bodyScrollOffset = 0;
    private ImplantTab activeTab = ImplantTab.TORSO;
    private int selectedInvSlot = -1;

    private float previewYaw = 20.0F;
    private boolean draggingPreview = false;

    private final List<SlotHitbox> cachedSlotHitboxes = new ArrayList<>();

    public CloningCapsuleScreen(CloningCapsuleMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CloningCapsuleMenu.BASE_GUI_WIDTH;
        this.imageHeight = CloningCapsuleMenu.BASE_GUI_HEIGHT;
        this.inventoryLabelX = CloningCapsuleMenu.PLAYER_INV_X;
        this.inventoryLabelY = CloningCapsuleMenu.PLAYER_INV_Y - 10;
    }

    @Override
    protected void init() {
        super.init();

        int lx = this.leftPos + LEFT_X;
        int cx = this.leftPos + CENTER_X;
        int py = this.topPos + PANEL_Y;

        this.closeButton = this.addRenderableWidget(
                Button.builder(Component.literal("x"), btn -> onClose())
                        .bounds(this.leftPos + this.imageWidth - 18, this.topPos + 3, 14, 13)
                        .build()
        );

        this.renameBox = new EditBox(
                this.font,
                lx + 4,
                py + PANEL_H - 36,
                LEFT_W - 30,
                14,
                Component.translatable("gui.createcybernetics.clone_capsule.label.name_placeholder")
        );
        this.renameBox.setMaxLength(CloneBodyRecord.MAX_NAME_LENGTH);
        this.renameBox.setHint(Component.translatable("gui.createcybernetics.clone_capsule.label.name_placeholder")
                .withStyle(ChatFormatting.DARK_GRAY));
        this.addRenderableWidget(this.renameBox);

        this.renameButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.rename"), btn -> onRenameClicked())
                        .bounds(lx + LEFT_W - 24, py + PANEL_H - 37, 20, 16)
                        .build()
        );

        this.transferButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.transfer"), btn -> onTransferClicked())
                        .bounds(lx + 4, py + PANEL_H - 19, LEFT_W - 8, 16)
                        .build()
        );

        this.growButton = this.addRenderableWidget(
                Button.builder(Component.translatable("gui.createcybernetics.clone_capsule.btn.grow"), btn -> onGrowClicked())
                        .bounds(cx + 6, py + PANEL_H - 19, CENTER_W - 12, 16)
                        .build()
        );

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

    private void onTransferClicked() {
        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        if (selected == null || selected.status() != CloneBodyStatus.READY) {
            return;
        }
        if (selected.bodyId().equals(ExpansionClientNetworkState.getActiveBodyId())) {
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
        UUID activeId = ExpansionClientNetworkState.getActiveBodyId();

        boolean canRename = selected != null && selected.status() != CloneBodyStatus.DESTROYED;
        this.renameButton.active = canRename && !this.renameBox.getValue().trim().isEmpty();

        boolean canTransfer = selected != null
                && selected.status() == CloneBodyStatus.READY
                && !selected.bodyId().equals(activeId);
        this.transferButton.active = canTransfer;

        this.growButton.active = isCapsuleEmpty();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int ox = this.leftPos;
        int oy = this.topPos;

        // Outer Create-steampunk chassis
        drawPanelBox(g, ox, oy, this.imageWidth, this.imageHeight, COL_FRAME_OUTER, COL_FRAME_BG, COL_BRASS_DARK);
        // Header brass bar
        g.fill(ox + 2, oy + 2, ox + this.imageWidth - 2, oy + 17, 0xFF23262B);
        g.fill(ox + 2, oy + 17, ox + this.imageWidth - 2, oy + 18, COL_BRASS);
        drawCornerRivets(g, ox + 3, oy + 3, this.imageWidth - 6, this.imageHeight - 6, COL_BRASS);

        // 3 main panels
        drawPanelBox(g, ox + LEFT_X, oy + PANEL_Y, LEFT_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_COPPER);
        drawPanelBox(g, ox + CENTER_X, oy + PANEL_Y, CENTER_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_BRASS);
        drawPanelBox(g, ox + RIGHT_X, oy + PANEL_Y, RIGHT_W, PANEL_H, COL_FRAME_OUTER, COL_PANEL_BG, COL_COPPER);

        // Bottom player inventory backdrop + slot wells
        drawPanelBox(g, ox + CloningCapsuleMenu.PLAYER_INV_X - 5, oy + CloningCapsuleMenu.PLAYER_INV_Y - 12,
                CloningCapsuleMenu.PLAYER_INV_WIDTH + 10, 90, COL_FRAME_OUTER, COL_PANEL_INNER, COL_BRASS_DARK);
        renderPlayerSlotBackgrounds(g, ox, oy);

        // Side info boxes flanking player inventory
        renderFlankingBoxes(g, ox, oy);

        // Panel contents
        renderLeftPanel(g, ox, oy, mouseX, mouseY);
        renderCenterPanel(g, ox, oy, mouseX, mouseY);
        renderRightPanel(g, ox, oy, mouseX, mouseY);
    }

    private void renderPlayerSlotBackgrounds(GuiGraphics g, int ox, int oy) {
        for (Slot slot : this.menu.slots) {
            int sx = ox + slot.x - 1;
            int sy = oy + slot.y - 1;
            boolean isSelected = slot.getContainerSlot() == this.selectedInvSlot && slot.hasItem();
            g.fill(sx, sy, sx + 18, sy + 18, isSelected ? COL_SLOT_SELECTED : COL_BRASS_DARK);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, COL_SLOT_BG);
        }
    }

    private void renderFlankingBoxes(GuiGraphics g, int ox, int oy) {
        // Left flank: capsule location & drag hint
        int lx = ox + LEFT_X;
        int ly = oy + 155;
        drawPanelBox(g, lx, ly, 92, 74, COL_FRAME_OUTER, COL_PANEL_INNER, COL_BRASS_DARK);
        BlockPos pos = this.menu.getCapsulePos();
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.coords"),
                lx + 4, ly + 6, COL_TEXT_MUTED, 0.72F);
        drawScaledText(g, Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()),
                lx + 4, ly + 15, COL_TEXT_LIGHT, 0.75F);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.drag_rotate"),
                lx + 4, ly + 32, COL_TEXT_MUTED, 0.65F);

        // Right flank: selected inventory implant quick-hint
        int rx = ox + 270;
        int ry = oy + 155;
        drawPanelBox(g, rx, ry, 92, 74, COL_FRAME_OUTER, COL_PANEL_INNER, COL_BRASS_DARK);
        ItemStack selStack = getSelectedInventoryStack();
        if (!selStack.isEmpty() && selStack.getItem() instanceof ICyberwareItem) {
            g.renderItem(selStack, rx + 5, ry + 6);
            String shortName = this.font.plainSubstrByWidth(selStack.getHoverName().getString(), 62);
            drawScaledText(g, Component.literal(shortName), rx + 24, ry + 9, COL_TEXT_LIGHT, 0.70F);
            drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.btn.install"),
                    rx + 5, ry + 28, COL_STATUS_READY, 0.70F);
        } else {
            drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.no_selection"),
                    rx + 5, ry + 8, COL_TEXT_MUTED, 0.70F);
        }
    }

    private void renderLeftPanel(GuiGraphics g, int ox, int oy, int mouseX, int mouseY) {
        int px = ox + LEFT_X;
        int py = oy + PANEL_Y;

        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.panel.bodies"),
                px + 5, py + 3, COL_BRASS, 0.80F);

        List<ExpansionPayloads.CloneBodyEntry> bodies = ExpansionClientNetworkState.getCloneBodies();
        int listX = px + 3;
        int listY = oy + BODY_LIST_Y;
        int listW = LEFT_W - 6;
        int listH = BODY_VISIBLE_ROWS * BODY_ROW_H + 1;
        g.fill(listX, listY, listX + listW, listY + listH, COL_PANEL_INNER);

        if (bodies.isEmpty()) {
            drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.empty"),
                    listX + 5, listY + 10, COL_TEXT_MUTED, 0.75F);
            return;
        }

        UUID activeId = ExpansionClientNetworkState.getActiveBodyId();
        for (int row = 0; row < BODY_VISIBLE_ROWS; row++) {
            int idx = this.bodyScrollOffset + row;
            if (idx >= bodies.size()) {
                break;
            }
            ExpansionPayloads.CloneBodyEntry entry = bodies.get(idx);
            int ry = listY + row * BODY_ROW_H + 1;
            boolean selected = entry.bodyId().equals(this.selectedBodyId);
            boolean hovered = mouseX >= listX + 1 && mouseX < listX + listW - 1
                    && mouseY >= ry && mouseY < ry + BODY_ROW_H - 1;

            int rowBg = selected ? 0xFF394B54 : (hovered ? 0xFF34383F : 0xFF282B30);
            int border = selected ? COL_VAT_BORDER : 0xFF1D2024;
            g.fill(listX + 1, ry, listX + listW - 1, ry + BODY_ROW_H - 1, border);
            g.fill(listX + 2, ry + 1, listX + listW - 2, ry + BODY_ROW_H - 2, rowBg);

            // Name & status color
            int statusColor = statusColor(entry.status());
            String name = this.font.plainSubstrByWidth(entry.customName(), 66);
            int nameColor = entry.status() == CloneBodyStatus.DESTROYED ? COL_TEXT_MUTED : COL_TEXT_LIGHT;
            drawScaledText(g, Component.literal(name), listX + 4, ry + 3, nameColor, 0.75F);

            String statusText = getStatusComponent(entry.status()).getString();
            drawScaledText(g, Component.literal(this.font.plainSubstrByWidth(statusText, 38)),
                    listX + listW - 34, ry + 3, statusColor, 0.60F);

            // Dimension + coords
            String dimShort = shortenDimension(entry.dimensionId());
            String loc = entry.hasCapsulePos()
                    ? String.format(Locale.ROOT, "%s %d,%d,%d", dimShort, entry.capsulePos().getX(), entry.capsulePos().getY(), entry.capsulePos().getZ())
                    : dimShort;
            drawScaledText(g, Component.literal(this.font.plainSubstrByWidth(loc, 94)),
                    listX + 4, ry + 12, COL_TEXT_MUTED, 0.62F);

            // Growth bar for GROWING bodies
            if (entry.status() == CloneBodyStatus.GROWING) {
                int barX = listX + 4;
                int barY = ry + BODY_ROW_H - 6;
                int barW = listW - 8;
                g.fill(barX, barY, barX + barW, barY + 3, 0xFF141619);
                int fillW = (int) (barW * (Mth.clamp(entry.growthProgress(), 0, 100) / 100.0F));
                g.fill(barX, barY, barX + fillW, barY + 3, COL_GROWTH_FILL);
            } else if (entry.bodyId().equals(activeId)) {
                g.fill(listX + 2, ry + 1, listX + 4, ry + BODY_ROW_H - 2, COL_STATUS_ACTIVE);
            }
        }

        // Scroll indicator
        if (bodies.size() > BODY_VISIBLE_ROWS) {
            int trackX = listX + listW - 2;
            int maxScroll = bodies.size() - BODY_VISIBLE_ROWS;
            int thumbH = Math.max(10, (listH * BODY_VISIBLE_ROWS) / bodies.size());
            int thumbY = listY + (int) (((listH - thumbH) * (float) this.bodyScrollOffset) / maxScroll);
            g.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, COL_BRASS);
        }
    }

    private void renderCenterPanel(GuiGraphics g, int ox, int oy, int mouseX, int mouseY) {
        int px = ox + CENTER_X;
        int py = oy + PANEL_Y;
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();

        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.panel.capsule"),
                px + 5, py + 3, COL_BRASS, 0.80F);

        // 3D bio-vat preview window
        int vx = ox + PREVIEW_X;
        int vy = oy + PREVIEW_Y;
        g.fill(vx, vy, vx + PREVIEW_W, vy + PREVIEW_H, COL_VAT_BORDER);
        g.fill(vx + 1, vy + 1, vx + PREVIEW_W - 1, vy + PREVIEW_H - 1, 0xFF162830);
        g.fill(vx + 1, vy + 1, vx + PREVIEW_W - 1, vy + PREVIEW_H - 1, COL_VAT_TINT);

        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            renderRotatingPlayerPreview(g, vx + PREVIEW_W / 2, vy + PREVIEW_H - 6, 26, player);
        }

        // Overlay status badge inside top of preview
        ExpansionPayloads.CloneBodyEntry selected = getSelectedBody();
        if (selected != null) {
            String badge = selected.customName() + " [" + getStatusComponent(selected.status()).getString() + "]";
            drawScaledText(g, Component.literal(this.font.plainSubstrByWidth(badge, 128)),
                    vx + 3, vy + 3, statusColor(selected.status()), 0.65F);
        } else if (isCapsuleEmpty()) {
            drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.empty"),
                    vx + 3, vy + 3, COL_TEXT_MUTED, 0.68F);
        }

        // Energy bar (FE)
        int energy = be != null ? be.getEnergyStored() : (selected != null ? selected.energyStored() : 0);
        int maxEnergy = Math.max(1, be != null ? be.getEnergyCapacity() : (selected != null ? selected.energyCapacity() : 1));
        int feBarY = vy + PREVIEW_H + 5;
        drawProgressBar(g, px + 6, feBarY, CENTER_W - 12, 8, energy / (float) maxEnergy, COL_FE_FILL);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.fe", energy, maxEnergy),
                px + 8, feBarY + 1, COL_TEXT_LIGHT, 0.62F);

        // Growth bar
        int growth = be != null && be.getStoredBodyId() != null
                ? be.getGrowthProgress()
                : (selected != null ? selected.growthProgress() : 0);
        int grBarY = feBarY + 11;
        drawProgressBar(g, px + 6, grBarY, CENTER_W - 12, 8, growth / 100.0F, COL_GROWTH_FILL);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.growth", growth),
                px + 8, grBarY + 1, COL_TEXT_LIGHT, 0.62F);

        // Kinetic RPM / SU indicator
        float rpm = be != null ? be.getLastKineticRpm() : (selected != null ? selected.kineticRpm() : 0.0F);
        boolean kineticOn = rpm > 0.0F;
        Component kineticLabel = kineticOn
                ? Component.translatable("gui.createcybernetics.clone_capsule.label.kinetic_active")
                : Component.translatable("gui.createcybernetics.clone_capsule.label.kinetic_idle");
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.rpm", String.format(Locale.ROOT, "%.0f", rpm)),
                px + 6, grBarY + 11, kineticOn ? COL_STATUS_READY : COL_TEXT_MUTED, 0.62F);
        drawScaledText(g, kineticLabel, px + 62, grBarY + 11, kineticOn ? COL_BRASS : COL_TEXT_MUTED, 0.58F);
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

            Quaternionf spin = new Quaternionf()
                    .rotateZ((float) Math.PI)
                    .rotateY((float) Math.toRadians(this.previewYaw));

            InventoryScreen.renderEntityInInventory(
                    g, cx, feetY, scale, new Vector3f(), spin, null, player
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

        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.panel.implants"),
                px + 5, py + 3, COL_BRASS, 0.80F);

        // Category tabs
        int tabW = (RIGHT_W - 6) / TAB_COUNT;
        int tx = px + 3;
        int ty = oy + TAB_Y;
        ImplantTab[] tabs = ImplantTab.values();
        for (int i = 0; i < tabs.length; i++) {
            ImplantTab tab = tabs[i];
            boolean selected = tab == this.activeTab;
            int bg = selected ? 0xFF47505A : 0xFF23262B;
            int border = selected ? COL_BRASS : COL_BRASS_DARK;
            g.fill(tx, ty, tx + tabW - 1, ty + TAB_H, border);
            g.fill(tx + 1, ty + 1, tx + tabW - 2, ty + TAB_H - (selected ? 0 : 1), bg);
            String shortLabel = this.font.plainSubstrByWidth(Component.translatable(tab.langKey).getString(), tabW + 4);
            drawScaledText(g, Component.literal(shortLabel), tx + 2, ty + 3, selected ? COL_TEXT_LIGHT : COL_TEXT_MUTED, 0.52F);
            tx += tabW;
        }

        // Slots area
        this.cachedSlotHitboxes.clear();
        CloningCapsuleBlockEntity be = this.menu.getBlockEntity();
        PlayerCyberwareData cwData = be != null ? be.getBodyCyberwareData() : null;

        int gridX = px + 4;
        int curY = ty + TAB_H + 5;
        g.fill(px + 3, ty + TAB_H + 1, px + RIGHT_W - 3, py + PANEL_H - 22, COL_PANEL_INNER);

        if (cwData == null) {
            drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.empty"),
                    gridX + 2, curY + 6, COL_TEXT_MUTED, 0.72F);
            return;
        }

        for (CyberwareSlot slotType : this.activeTab.slots) {
            drawScaledText(g, Component.literal(slotType.name()), gridX, curY, COL_COPPER, 0.58F);
            curY += 7;
            int maxCols = Math.min(5, slotType.size);
            for (int i = 0; i < slotType.size; i++) {
                int col = i % maxCols;
                int row = i / maxCols;
                int sx = gridX + col * (IMPLANT_SLOT_SIZE + 2);
                int sy = curY + row * (IMPLANT_SLOT_SIZE + 1);

                InstalledCyberware installed = cwData.get(slotType, i);
                ItemStack display = (installed != null && installed.getItem() != null)
                        ? installed.getItem()
                        : ItemStack.EMPTY;
                ItemStack def = DefaultOrgans.get(slotType, i);
                boolean isDefault = !display.isEmpty() && def != null && !def.isEmpty() && display.is(def.getItem());

                boolean hovered = mouseX >= sx && mouseX < sx + IMPLANT_SLOT_SIZE
                        && mouseY >= sy && mouseY < sy + IMPLANT_SLOT_SIZE;

                int border = hovered ? COL_SLOT_SELECTED : (isDefault ? COL_BRASS_DARK : (display.isEmpty() ? 0xFF2D3138 : COL_BRASS));
                g.fill(sx, sy, sx + IMPLANT_SLOT_SIZE, sy + IMPLANT_SLOT_SIZE, border);
                g.fill(sx + 1, sy + 1, sx + IMPLANT_SLOT_SIZE - 1, sy + IMPLANT_SLOT_SIZE - 1, COL_SLOT_BG);

                if (!display.isEmpty()) {
                    g.renderItem(display, sx + 1, sy + 1);
                }

                this.cachedSlotHitboxes.add(new SlotHitbox(sx, sy, slotType, i, display, isDefault));
            }
            int rowsUsed = (slotType.size + maxCols - 1) / maxCols;
            curY += rowsUsed * (IMPLANT_SLOT_SIZE + 1) + 2;
        }

        // Summary: Humanity & installed count / capacity
        int sumY = py + PANEL_H - 19;
        int humanity = cwData.getHumanity();
        int implantCount = be != null ? be.getInstalledImplantStacks().size() : 0;
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.humanity", humanity),
                px + 5, sumY, humanity >= 15 ? COL_STATUS_READY : COL_STATUS_GROWING, 0.65F);
        drawScaledText(g, Component.translatable("gui.createcybernetics.clone_capsule.label.implants_count", implantCount),
                px + 5, sumY + 8, COL_TEXT_MUTED, 0.62F);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, this.title, 8, 5, COL_BRASS, false);
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_TEXT_MUTED, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        renderImplantSlotTooltips(g, mouseX, mouseY);
    }

    private void renderImplantSlotTooltips(GuiGraphics g, int mouseX, int mouseY) {
        for (SlotHitbox box : this.cachedSlotHitboxes) {
            if (box.contains(mouseX, mouseY)) {
                if (!box.displayStack().isEmpty()) {
                    g.renderTooltip(this.font, box.displayStack(), mouseX, mouseY);
                } else {
                    g.renderTooltip(this.font,
                            Component.literal(box.slot().name() + " #" + (box.index() + 1)),
                            mouseX, mouseY);
                }
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int ox = this.leftPos;
        int oy = this.topPos;

        // Track 3D preview dragging
        int vx = ox + PREVIEW_X;
        int vy = oy + PREVIEW_Y;
        if (button == 0 && mouseX >= vx && mouseX < vx + PREVIEW_W && mouseY >= vy && mouseY < vy + PREVIEW_H) {
            this.draggingPreview = true;
            return true;
        }

        // Body list row selection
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

        // Clicking capsule implant slots (install from selected inventory item, or remove non-default)
        if (button == 0 || button == 1) {
            for (SlotHitbox box : this.cachedSlotHitboxes) {
                if (box.contains(mouseX, mouseY)) {
                    ItemStack selectedInv = getSelectedInventoryStack();
                    boolean canInstall = button == 0
                            && !selectedInv.isEmpty()
                            && selectedInv.getItem() instanceof ICyberwareItem cw
                            && cw.supportsSlot(selectedInv, box.slot());
                    if (canInstall && (box.displayStack().isEmpty() || box.isDefault())) {
                        this.menu.installImplantFromInventory(box.slot(), box.index(), this.selectedInvSlot);
                        return true;
                    }
                    if (!box.displayStack().isEmpty() && !box.isDefault()) {
                        this.menu.removeImplant(box.slot(), box.index());
                        return true;
                    }
                    if (canInstall) {
                        this.menu.installImplantFromInventory(box.slot(), box.index(), this.selectedInvSlot);
                        return true;
                    }
                    return true;
                }
            }
        }

        // Highlight clicked player inventory implant for quick preloading
        if (button == 0 && this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
            ItemStack st = this.hoveredSlot.getItem();
            if (st.getItem() instanceof ICyberwareItem) {
                this.selectedInvSlot = this.hoveredSlot.getContainerSlot();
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

    private ItemStack getSelectedInventoryStack() {
        if (this.selectedInvSlot < 0 || this.selectedInvSlot >= this.menu.getPlayerInventory().items.size()) {
            return ItemStack.EMPTY;
        }
        return this.menu.getPlayerInventory().items.get(this.selectedInvSlot);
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

    private static Component getStatusComponent(CloneBodyStatus status) {
        return switch (status) {
            case GROWING -> Component.translatable("gui.createcybernetics.clone_capsule.status.growing");
            case READY -> Component.translatable("gui.createcybernetics.clone_capsule.status.ready");
            case ACTIVE -> Component.translatable("gui.createcybernetics.clone_capsule.status.active");
            case DESTROYED -> Component.translatable("gui.createcybernetics.clone_capsule.status.destroyed");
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
