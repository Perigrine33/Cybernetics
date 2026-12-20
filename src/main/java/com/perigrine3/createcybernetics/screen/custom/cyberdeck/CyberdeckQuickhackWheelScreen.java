package com.perigrine3.createcybernetics.screen.custom.cyberdeck;

import com.perigrine3.createcybernetics.client.RadialMenuController;
import com.mojang.blaze3d.systems.RenderSystem;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.entity.custom.JackedInPlayerBodyEntity;
import com.perigrine3.createcybernetics.common.enchantment.CyberwareEnchantments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.quickhack.QuickhackProgramData;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.network.payload.CastCyberdeckQuickhackPayload;
import com.perigrine3.createcybernetics.item.cyberware.brain.CyberdeckItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class CyberdeckQuickhackWheelScreen extends Screen {

    private static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "cyberdeck_quickhack_wheel");

    private static final ResourceLocation SLOT_EMPTY = slotTexture("empty");
    private static final ResourceLocation SLOT_SELECTION = slotTexture("selection");
    private static final ResourceLocation SLOT_COOLDOWN = slotTexture("cooldown");

    private static final int TEXTURE_WIDTH = 513;
    private static final int TEXTURE_HEIGHT = 577;
    private static final int SLOT_U = 30;
    private static final int SLOT_V = 271;
    private static final int SLOT_REGION_WIDTH = 402;
    private static final int SLOT_REGION_HEIGHT = 55;
    private static final int SLOT_HEIGHT = 24;
    private static final int SLOT_STEP = 28;
    private static final float OVERLAY_SCALE = 0.5F;
    private static final int OUTER_ROW_OFFSET = 6;

    private static final int RAM_AFFORDABLE_COLOR = 0xFF7FDBFF;
    private static final int RAM_UNAFFORDABLE_COLOR = 0xFFFF5555;

    private static boolean OPEN = false;
    private static int SELECTED_INDEX = 0;

    private record Entry(ItemStack icon, int cyberdeckSlot, int ramCost) {}
    private static final List<Entry> ENTRIES = new ArrayList<>();

    public CyberdeckQuickhackWheelScreen() {
        super(Component.empty());
    }

    @Override
    protected void init() {
        open();

        if (this.minecraft != null && this.minecraft.screen == this) {
            this.minecraft.setScreen(null);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
    }

    public boolean shouldBlurBackground() {
        return false;
    }

    @Override
    public void onClose() {
        OPEN = false;
        super.onClose();
    }

    public static boolean isOpen() {
        return OPEN;
    }

    public static void close() {
        OPEN = false;
    }

    public static void open() {
        RadialMenuController.prepareToOpen(RadialMenuController.Wheel.QUICKHACKS);
        OPEN = true;
        SELECTED_INDEX = 0;
    }

    private static String quickhackDisplayName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";

        if (QuickhackProgramData.hasProgram(stack)) {
            String programName = QuickhackProgramData.getName(stack);
            return programName.isBlank() ? "Quickhack.exe" : programName + ".exe";
        }

        return Component.translatable(stack.getDescriptionId() + ".desc").getString();
    }

    public static Entity getValidTarget(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return null;
        }

        if (mc.player.hasEffect(ModEffects.SYNAPSE_BURNOUT)) return null;
        Entity viewer = mc.player;
        Vec3 eyePos = viewer.getEyePosition();
        Vec3 look = viewer.getViewVector(1.0F);
        Vec3 end = eyePos.add(look.scale(CyberdeckItem.QUICKHACK_RANGE));

        AABB searchBox = viewer.getBoundingBox()
                .expandTowards(look.scale(CyberdeckItem.QUICKHACK_RANGE))
                .inflate(1.0D);

        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                viewer,
                eyePos,
                end,
                searchBox,
                entity -> !entity.isSpectator() && entity.isPickable() && entity.isAlive(),
                CyberdeckItem.QUICKHACK_RANGE * CyberdeckItem.QUICKHACK_RANGE
        );

        if (hit == null) {
            return null;
        }

        Entity target = hit.getEntity();
        if (target == null || !target.isAlive()) {
            return null;
        }

        var id = target instanceof JackedInPlayerBodyEntity body ? body.getOwnerUUID() : target.getUUID();
        if (id != null && mc.player.getData(ModAttachments.CYBERWARE).iceHiddenTargets()
                .getLong(id.toString()) > mc.level.getGameTime()) return null;
        return target;
    }

    private static void castSelected(Minecraft mc) {
        if (isCoolingDown(mc) || rebuildEntries(mc) == null || ENTRIES.isEmpty()) return;

        Entity target = getValidTarget(mc);
        if (target == null) return;

        Entry selected = ENTRIES.get(SELECTED_INDEX);
        PacketDistributor.sendToServer(new CastCyberdeckQuickhackPayload(selected.cyberdeckSlot(), target.getId()));
    }

    private static boolean isCoolingDown(Minecraft mc) {
        return mc.player != null && mc.player.getCooldowns().isOnCooldown(ModItems.BRAINUPGRADES_CYBERDECK.get());
    }

    @EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class ClientModBus {
        @SubscribeEvent
        public static void registerGuiLayers(RegisterGuiLayersEvent event) {
            event.registerAboveAll(LAYER_ID, CyberdeckQuickhackWheelScreen::renderHudLayer);
        }
    }

    @EventBusSubscriber(modid = CreateCybernetics.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static final class ClientGameBus {

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            if (!OPEN) return;

            Minecraft mc = Minecraft.getInstance();
            if (mc.screen != null) {
                close();
                return;
            }

            KeyMapping attack = mc.options.keyAttack;
            if (attack != null && attack.isDown()) {
                attack.setDown(false);
            }
        }

        @SubscribeEvent
        public static void onMouseButton(InputEvent.MouseButton.Pre event) {
            if (!OPEN) return;
            if (event.getAction() != GLFW.GLFW_PRESS) return;

            Minecraft mc = Minecraft.getInstance();

            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                event.setCanceled(true);

                KeyMapping attack = mc.options.keyAttack;
                if (attack != null) attack.setDown(false);

                castSelected(mc);
                return;
            }

            if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                event.setCanceled(true);
                close();
            }
        }

        @SubscribeEvent
        public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
            if (!OPEN) return;

            double delta = event.getScrollDeltaY();
            if (delta == 0.0D) return;

            event.setCanceled(true);
            Minecraft mc = Minecraft.getInstance();
            if (isCoolingDown(mc) || rebuildEntries(mc) == null || ENTRIES.isEmpty()) return;

            SELECTED_INDEX = Math.floorMod(SELECTED_INDEX + (delta > 0.0D ? -1 : 1), ENTRIES.size());
        }
    }

    private static void renderHudLayer(GuiGraphics graphics, DeltaTracker delta) {
        if (!OPEN) return;

        Minecraft mc = Minecraft.getInstance();
        PlayerCyberwareData data = mc.screen == null ? rebuildEntries(mc) : null;
        if (data == null) {
            close();
            return;
        }

        int leftMargin = 8;
        int width = Math.min(176, graphics.guiWidth() * 2 / 5 - leftMargin - OUTER_ROW_OFFSET);
        if (width < 48) return;
        int left = leftMargin + Math.round((width + OUTER_ROW_OFFSET) * OVERLAY_SCALE) - 12;
        float stackHeight = PlayerCyberwareData.CYBERDECK_QUICKHACK_SLOT_COUNT * SLOT_STEP * OVERLAY_SCALE;
        int top = Math.max(12, Math.round((graphics.guiHeight() - stackHeight) / 2));

        var pose = graphics.pose();
        pose.pushPose();
        try {
            pose.translate(left, top, 0);
            pose.scale(OVERLAY_SCALE, OVERLAY_SCALE, 1.0F);
            renderOverlay(graphics, mc, data, width);
        } finally {
            pose.popPose();
        }
    }

    private static void renderOverlay(GuiGraphics graphics, Minecraft mc, PlayerCyberwareData data, int width) {
        boolean coolingDown = isCoolingDown(mc);

        Entity target = getValidTarget(mc);
        String targetText = target == null ? "No target" : target.getDisplayName().getString();
        targetText = mc.font.plainSubstrByWidth(targetText, width);
        int targetX = OUTER_ROW_OFFSET + width - mc.font.width(targetText);
        graphics.drawString(mc.font, targetText, targetX, -14, 0xFFFFFFFF, true);

        for (int i = 0; i < ENTRIES.size(); i++) {
            // The outer rows sit slightly to the right, as in the layout reference.
            int rowX = i == 0 || i == 3 ? OUTER_ROW_OFFSET : 0;
            int rowY = i * SLOT_STEP;
            Entry entry = ENTRIES.get(i);

            RenderSystem.enableBlend();
            drawSlot(graphics, SLOT_EMPTY, rowX, rowY, width);
            if (coolingDown) {
                drawSlot(graphics, SLOT_COOLDOWN, rowX, rowY, width);
            } else if (i == SELECTED_INDEX) {
                drawSlot(graphics, SLOT_SELECTION, rowX, rowY, width);
            }
            RenderSystem.disableBlend();

            int iconX = rowX + width - Math.max(18, Math.round(width * 0.06F) + 8);
            graphics.renderItem(entry.icon(), iconX, rowY + 4);

            String name = quickhackDisplayName(entry.icon());
            int textX = rowX + 7;
            graphics.drawString(mc.font, mc.font.plainSubstrByWidth(name, iconX - textX - 4),
                    textX, rowY + 4, 0xFFFFFFFF, true);
            int ramColor = data.getCyberdeckRam() >= entry.ramCost() ? RAM_AFFORDABLE_COLOR : RAM_UNAFFORDABLE_COLOR;
            graphics.drawString(mc.font, entry.ramCost() + " RAM", textX, rowY + 13, ramColor, true);
        }

        if (coolingDown) {
            Item cyberdeck = ModItems.BRAINUPGRADES_CYBERDECK.get();
            float percent = mc.player.getCooldowns().getCooldownPercent(cyberdeck, 0.0F);
            int duration = CyberwareEnchantments.cooldown(mc.player, CyberwareSlot.BRAIN, cyberdeck,
                    CyberdeckItem.QUICKHACK_COOLDOWN_TICKS);
            float seconds = Mth.ceil(percent * duration) / 20.0F;
            graphics.drawString(mc.font, String.format("Cooldown: %.1fs", seconds), 0,
                    ENTRIES.size() * SLOT_STEP + 2, 0xFFFF5555, true);
        } else if (ENTRIES.isEmpty()) {
            graphics.drawString(mc.font, "No quickhacks loaded", 0, 0, 0xFFFF5555, true);
        }
    }

    private static ResourceLocation slotTexture(String state) {
        return ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID,
                "textures/gui/quickhacks/quickhack_slot_" + state + ".png");
    }

    private static void drawSlot(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale((float) width / SLOT_REGION_WIDTH, (float) SLOT_HEIGHT / SLOT_REGION_HEIGHT, 1);
        graphics.blit(texture, 0, 0, SLOT_U, SLOT_V, SLOT_REGION_WIDTH, SLOT_REGION_HEIGHT,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        graphics.pose().popPose();
    }

    private static PlayerCyberwareData rebuildEntries(Minecraft mc) {
        ENTRIES.clear();

        if (mc.player == null) return null;
        if (!mc.player.hasData(ModAttachments.CYBERWARE)) return null;

        PlayerCyberwareData data = mc.player.getData(ModAttachments.CYBERWARE);
        if (data == null) return null;

        for (int i = 0; i < PlayerCyberwareData.CYBERDECK_QUICKHACK_SLOT_COUNT; i++) {
            ItemStack stack = data.getCyberdeckStack(i);
            if (stack == null || stack.isEmpty()) continue;

            int ramCost = QuickhackProgramData.getRamCost(stack);

            ENTRIES.add(new Entry(stack.copy(), i, ramCost));
        }

        if (SELECTED_INDEX >= ENTRIES.size()) {
            SELECTED_INDEX = Math.max(0, ENTRIES.size() - 1);
        }

        return data;
    }

}
