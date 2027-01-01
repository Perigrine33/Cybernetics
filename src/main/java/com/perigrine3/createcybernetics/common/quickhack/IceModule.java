package com.perigrine3.createcybernetics.common.quickhack;

import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.effect.ModEffects;
import com.perigrine3.createcybernetics.item.cyberware.brain.ICEProtocolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Locale;

public enum IceModule {
    DEFAULT(75, ChatFormatting.GRAY),
    BLACK(80, ChatFormatting.DARK_GRAY),
    RED(60, ChatFormatting.RED),
    ORANGE(60, ChatFormatting.GOLD),
    YELLOW(25, ChatFormatting.YELLOW),
    GREEN(50, ChatFormatting.GREEN),
    BLUE(50, ChatFormatting.AQUA),
    PURPLE(15, ChatFormatting.LIGHT_PURPLE);

    private static final String MODULE = "CreateCyberneticsIceModule";
    private static final String LEARNED = "IceLearnedUntil";
    private static final String HIDDEN = "IceHiddenTargets";
    private final int chance;
    public final ChatFormatting color;

    IceModule(int chance, ChatFormatting color) {
        this.chance = chance;
        this.color = color;
    }

    public Component description() {
        return Component.translatable("tooltip.createcybernetics." + name().toLowerCase(Locale.ROOT) + "_ice").withStyle(color);
    }

    public static ItemStack implant(ServerPlayer player) {
        var data = player.getExistingDataOrNull(ModAttachments.CYBERWARE);
        if (data == null) return ItemStack.EMPTY;
        var brain = data.getAll().get(CyberwareSlot.BRAIN);
        if (brain != null) {
            for (var entry : brain) {
                if (entry != null && entry.getItem().getItem() instanceof ICEProtocolItem) {
                    return entry.getItem();
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public void install(ItemStack implant) {
        CustomData.update(DataComponents.CUSTOM_DATA, implant, tag -> {
            tag.putString(MODULE, name());
            tag.remove(LEARNED);
        });
    }

    public static IceModule read(ItemStack implant) {
        String id = implant.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(MODULE);
        for (IceModule module : values()) {
            if (module.name().equals(id)) return module;
        }
        return DEFAULT;
    }

    // Orange ICE is specific to the attacking deck. Players sync this list to their targeting wheel.
    private static CompoundTag hiddenTargets(LivingEntity caster) {
        if (caster instanceof ServerPlayer player) {
            return player.getData(ModAttachments.CYBERWARE).iceHiddenTargets();
        }
        CompoundTag root = caster.getPersistentData();
        if (!root.contains(HIDDEN)) {
            root.put(HIDDEN, new CompoundTag());
        }
        return root.getCompound(HIDDEN);
    }

    public static boolean hiddenFrom(LivingEntity caster, LivingEntity target) {
        return hiddenTargets(caster).getLong(target.getStringUUID()) > caster.level().getGameTime();
    }

    public boolean intercept(QuickhackExecutionContext context, ItemStack implant) {
        LivingEntity defender = context.target();
        LivingEntity attacker = context.caster();
        long now = defender.level().getGameTime();
        boolean learned = this == RED && implant.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getLong(LEARNED) > now;
        boolean blocked = learned || defender.getRandom().nextInt(100) < chance;
        if (blocked) {
            switch (this) {
                case BLACK -> {
                    attacker.addEffect(new MobEffectInstance(ModEffects.SYNAPSE_BURNOUT, 3600));
                    if (attacker instanceof ServerPlayer player && player.hasEffect(ModEffects.SYNAPSE_BURNOUT)) {
                        player.getData(ModAttachments.CYBERWARE).setCyberdeckRam(player, 0);
                        ModAttachments.syncCyberware(player);
                    }
                }
                case RED -> {
                    if (!learned) {
                        CustomData.update(DataComponents.CUSTOM_DATA, implant, tag -> tag.putLong(LEARNED, now + 3600));
                    }
                }
                case YELLOW ->
                        attacker.addEffect(new MobEffectInstance(ModEffects.YELLOW_ICE, 600, 0, false, false, false));
                case GREEN -> {
                    attacker.igniteForSeconds(20);
                    // Execute directly so two Green modules cannot bounce the same cast indefinitely.
                    var reflected = QuickhackExecutionContext.create(defender, attacker, context.quickhack());
                    if (reflected != null) {
                        var result = QuickhackExecutor.execute(reflected);
                        QuickhackRuntimeManager.trackCastOutline(reflected, result.success());
                    }
                }
            }
        } else {
            switch (this) {
                case ORANGE -> {
                    var hidden = hiddenTargets(attacker);
                    hidden.getAllKeys().removeIf(key -> hidden.getLong(key) <= now);
                    hidden.putLong(defender.getStringUUID(), now + 2400);
                    if (attacker instanceof ServerPlayer player) {
                        player.getData(ModAttachments.CYBERWARE).setDirty();
                        ModAttachments.syncCyberware(player);
                    }
                }
                case BLUE -> attacker.addEffect(new MobEffectInstance(MobEffects.GLOWING, 1800));
                case PURPLE -> {
                    attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 600));
                    if (attacker instanceof ServerPlayer player) {
                        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
                        // The normal cost was already paid before ICE rolled.
                        int extra = QuickhackProgramData.getRamCost(context.quickhack());
                        data.setCyberdeckRam(player, Math.max(0, data.getCyberdeckRam() - extra));
                        ModAttachments.syncCyberware(player);
                    }
                }
            }
        }
        return blocked;
    }
}
