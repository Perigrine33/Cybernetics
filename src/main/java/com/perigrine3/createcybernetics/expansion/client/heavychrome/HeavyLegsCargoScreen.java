package com.perigrine3.createcybernetics.expansion.client.heavychrome;

import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyLegsCargoMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Procedural container screen for the Heavy Legs 9-slot cargo compartment ({@code 176x133}).
 * Draws a Create/Cybernetics dark-slate chassis with brass-chrome trim and no PNG dependency.
 */
public class HeavyLegsCargoScreen extends AbstractContainerScreen<HeavyLegsCargoMenu> {

    public static final int GUI_WIDTH = 176;
    public static final int GUI_HEIGHT = 133;

    private static final int COL_FRAME_OUTER = 0xFF1A1C20;
    private static final int COL_FRAME_BG = 0xFF2A2D32;
    private static final int COL_HEADER_BG = 0xFF23262B;
    private static final int COL_PANEL_INNER = 0xFF22252A;
    private static final int COL_BRASS = 0xFFC9A44C;
    private static final int COL_BRASS_DARK = 0xFF7D6124;
    private static final int COL_CHROME = 0xFF8C9AA8;
    private static final int COL_CHROME_DARK = 0xFF47505A;
    private static final int COL_SLOT_BG = 0xFF1D2024;
    private static final int COL_CARGO_SLOT_BG = 0xFF182026;
    private static final int COL_SLOT_HILITE = 0xFF3A414A;
    private static final int COL_TEXT_TITLE = 0xFFE6C873;
    private static final int COL_TEXT_MUTED = 0xFFA29E93;

    public HeavyLegsCargoScreen(HeavyLegsCargoMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = GUI_WIDTH;
        this.imageHeight = GUI_HEIGHT;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 40;
    }

    @Override
    protected void init() {
        super.init();
        // Keep safely centered and clamped across GUI Scale 1–4.
        this.leftPos = (this.width >= this.imageWidth + 4)
                ? Math.max(2, Math.min(this.leftPos, this.width - this.imageWidth - 2))
                : Math.max(0, (this.width - this.imageWidth) / 2);
        this.topPos = (this.height >= this.imageHeight + 4)
                ? Math.max(2, Math.min(this.topPos, this.height - this.imageHeight - 2))
                : Math.max(0, (this.height - this.imageHeight) / 2);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int ox = this.leftPos;
        int oy = this.topPos;

        // Outer chassis with brass-chrome border and recessed header strip.
        drawPanelBox(guiGraphics, ox, oy, this.imageWidth, this.imageHeight, COL_FRAME_OUTER, COL_FRAME_BG, COL_BRASS_DARK);
        guiGraphics.fill(ox + 2, oy + 2, ox + this.imageWidth - 2, oy + 15, COL_HEADER_BG);
        guiGraphics.fill(ox + 2, oy + 15, ox + this.imageWidth - 2, oy + 16, COL_BRASS);
        drawCornerRivets(guiGraphics, ox + 4, oy + 4, this.imageWidth - 8, this.imageHeight - 8, COL_BRASS);

        // Recessed bay backing for cargo row and player inventory.
        drawPanelBox(guiGraphics, ox + 6, oy + 16, 164, 22, COL_FRAME_OUTER, COL_PANEL_INNER, COL_CHROME_DARK);
        drawPanelBox(guiGraphics, ox + 6, oy + 49, 164, 79, COL_FRAME_OUTER, COL_PANEL_INNER, COL_CHROME_DARK);

        // Slot wells aligned strictly to menu slot coordinates.
        for (Slot slot : this.menu.slots) {
            int sx = ox + slot.x - 1;
            int sy = oy + slot.y - 1;
            boolean isCargo = slot.index < HeavyLegsCargoMenu.CARGO_SLOT_COUNT;
            drawSlotWell(guiGraphics, sx, sy, isCargo);
        }

        // Subtle divider between main inventory (3x9) and hotbar (1x9).
        guiGraphics.fill(ox + 8, oy + 106, ox + this.imageWidth - 8, oy + 107, COL_CHROME_DARK);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, COL_TEXT_TITLE, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, COL_TEXT_MUTED, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderTooltip(guiGraphics, mouseX, mouseY);
    }

    private static void drawPanelBox(GuiGraphics g, int x, int y, int w, int h, int outer, int fill, int innerBorder) {
        g.fill(x, y, x + w, y + h, outer);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, innerBorder);
        g.fill(x + 2, y + 2, x + w - 2, y + h - 2, fill);
    }

    private static void drawSlotWell(GuiGraphics g, int x, int y, boolean cargoAccent) {
        int border = cargoAccent ? COL_CHROME : COL_BRASS_DARK;
        int shadow = cargoAccent ? COL_CHROME_DARK : COL_FRAME_OUTER;
        int bg = cargoAccent ? COL_CARGO_SLOT_BG : COL_SLOT_BG;

        g.fill(x, y, x + 18, y + 18, border);
        // Top-left dark bevel, bottom-right highlight for recessed depth.
        g.fill(x, y, x + 17, y + 1, shadow);
        g.fill(x, y, x + 1, y + 17, shadow);
        g.fill(x + 1, y + 17, x + 18, y + 18, COL_SLOT_HILITE);
        g.fill(x + 17, y + 1, x + 18, y + 18, COL_SLOT_HILITE);
        g.fill(x + 1, y + 1, x + 17, y + 17, bg);
    }

    private static void drawCornerRivets(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + 1, y + 1, color);
        g.fill(x + w - 1, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + 1, y + h, color);
        g.fill(x + w - 1, y + h - 1, x + w, y + h, color);
    }
}
