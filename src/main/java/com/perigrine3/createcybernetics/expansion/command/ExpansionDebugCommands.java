package com.perigrine3.createcybernetics.expansion.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * Debug commands for Stage 3 expansion testing, merged under {@code /cc_debug}.
 */
public final class ExpansionDebugCommands {

    private ExpansionDebugCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("cc_debug").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("load_preset").requires(src -> src.hasPermission(2))
                                .then(Commands.literal("engineer")
                                        .executes(ctx -> loadPreset(ctx.getSource(), "engineer", engineerPreset())))
                                .then(Commands.literal("miner")
                                        .executes(ctx -> loadPreset(ctx.getSource(), "miner", minerPreset())))
                                .then(Commands.literal("combat")
                                        .executes(ctx -> loadPreset(ctx.getSource(), "combat", combatPreset())))
                        )
                        .then(Commands.literal("recharge").requires(src -> src.hasPermission(2))
                                .executes(ctx -> recharge(ctx.getSource()))
                        )
        );
    }

    private static List<Supplier<? extends Item>> engineerPreset() {
        return List.of(
                ModItems.BASECYBERWARE_CYBEREYES,
                ExpansionItems.EYEUPGRADES_ENGINEERLENS,
                ExpansionItems.HEARTUPGRADES_KINETICGENERATOR,
                ExpansionItems.ORGANSUPGRADES_CARBONFILTER,
                ExpansionItems.LUNGSUPGRADES_PNEUMATICBOOST,
                ModItems.ORGANSUPGRADES_DENSEBATTERY
        );
    }

    private static List<Supplier<? extends Item>> minerPreset() {
        return List.of(
                ModItems.BASECYBERWARE_CYBEREYES,
                ExpansionItems.EYEUPGRADES_MINERALSONAR,
                ExpansionItems.EYEUPGRADES_ADAPTIVENIGHTVISION,
                ExpansionItems.ORGANSUPGRADES_STEAMBOILER,
                ExpansionItems.LUNGSUPGRADES_CRYOCONDENSER,
                ModItems.ORGANSUPGRADES_DENSEBATTERY
        );
    }

    private static List<Supplier<? extends Item>> combatPreset() {
        return List.of(
                ModItems.BASECYBERWARE_CYBEREYES,
                ExpansionItems.EYEUPGRADES_THERMALSCANNER,
                ExpansionItems.HEARTUPGRADES_ADRENALINEPUMP,
                ExpansionItems.HEARTUPGRADES_EMERGENCY_DEFIBRILLATOR,
                ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER,
                ModItems.ORGANSUPGRADES_DENSEBATTERY
        );
    }

    private static int loadPreset(CommandSourceStack src, String presetName, List<Supplier<? extends Item>> preset)
            throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            src.sendFailure(Component.literal("Player has no cyberware data attached."));
            return 0;
        }

        int installed = 0;
        int skipped = 0;
        for (Supplier<? extends Item> ref : preset) {
            if (ref == null) {
                skipped++;
                continue;
            }
            Item item = ref.get();
            if (item == null) {
                skipped++;
                continue;
            }
            if (data.commandInstall(player, new ItemStack(item))) {
                installed++;
            } else {
                skipped++;
            }
        }

        data.recomputeHumanityBaseFromInstalled(player);
        int capacity = data.getTotalEnergyCapacity(player);
        int missing = Math.max(0, capacity - data.getEnergyStored());
        if (missing > 0) {
            data.receiveEnergy(player, missing);
        }
        data.setDirty();
        ModAttachments.syncCyberware(player);
        ExpansionAttachments.syncNow(player);

        int installedCount = installed;
        int skippedCount = skipped;
        int totalCount = preset.size();
        int finalEnergy = data.getEnergyStored();
        src.sendSuccess(() -> Component.literal("Loaded preset '" + presetName + "' on ")
                .append(player.getDisplayName())
                .append(Component.literal(": " + installedCount + " installed, " + skippedCount
                        + " skipped (already installed or slot full), " + totalCount
                        + " total. Energy: " + finalEnergy + "/" + capacity + ".")), true);
        return installedCount;
    }

    private static int recharge(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            src.sendFailure(Component.literal("Player has no cyberware data attached."));
            return 0;
        }

        int capacity = data.getTotalEnergyCapacity(player);
        int missing = Math.max(0, capacity - data.getEnergyStored());
        if (missing > 0) {
            data.receiveEnergy(player, missing);
        }
        data.setDirty();
        ModAttachments.syncCyberware(player);

        ExpansionPlayerState state = ExpansionAttachments.get(player);
        state.setOverheat(0.0F);
        state.setOverheatLockedOut(false);
        state.resetAllCooldowns();
        ExpansionAttachments.syncNow(player);

        int newEnergy = data.getEnergyStored();
        src.sendSuccess(() -> Component.literal("Recharged ")
                .append(player.getDisplayName())
                .append(Component.literal(": energy " + newEnergy + "/" + capacity
                        + ", overheat cleared, lockout disabled, cooldowns reset.")), true);
        return 1;
    }
}
