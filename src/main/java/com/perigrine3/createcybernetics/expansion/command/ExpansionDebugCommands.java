package com.perigrine3.createcybernetics.expansion.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.api.InstalledCyberware;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.expansion.ExpansionItems;
import com.perigrine3.createcybernetics.expansion.clone.CloneBlocks;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyRecord;
import com.perigrine3.createcybernetics.expansion.clone.CloneBodyStatus;
import com.perigrine3.createcybernetics.expansion.clone.CloneRegistrySavedData;
import com.perigrine3.createcybernetics.expansion.clone.CloneTransferResult;
import com.perigrine3.createcybernetics.expansion.clone.CloneTransferService;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlock;
import com.perigrine3.createcybernetics.expansion.clone.CloningCapsuleBlockEntity;
import com.perigrine3.createcybernetics.expansion.heavychrome.HeavyChromeEvents;
import com.perigrine3.createcybernetics.expansion.network.ExpansionPayloads;
import com.perigrine3.createcybernetics.expansion.state.ExpansionAttachments;
import com.perigrine3.createcybernetics.expansion.state.ExpansionPlayerState;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Debug commands for Stage 3/4 expansion testing, merged under {@code /cc_debug}.
 */
public final class ExpansionDebugCommands {

    private static final List<String> PRESET_NAMES = List.of("engineer", "miner", "combat", "fullborg");
    private static final double CAPSULE_PICK_DISTANCE = 6.0D;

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
                                .then(Commands.literal("fullborg")
                                        .executes(ctx -> loadPreset(ctx.getSource(), "fullborg", fullborgPreset())))
                        )
                        .then(Commands.literal("recharge").requires(src -> src.hasPermission(2))
                                .executes(ctx -> recharge(ctx.getSource()))
                        )
                        .then(Commands.literal("clone").requires(src -> src.hasPermission(2))
                                .then(Commands.literal("create").requires(src -> src.hasPermission(2))
                                        .then(Commands.argument("name", StringArgumentType.string())
                                                .executes(ctx -> cloneCreate(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "name"),
                                                        null
                                                ))
                                                .then(Commands.argument("preset", StringArgumentType.word())
                                                        .suggests((ctx, builder) ->
                                                                SharedSuggestionProvider.suggest(PRESET_NAMES, builder))
                                                        .executes(ctx -> cloneCreate(
                                                                ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "name"),
                                                                StringArgumentType.getString(ctx, "preset")
                                                        ))
                                                )
                                        )
                                )
                                .then(Commands.literal("list").requires(src -> src.hasPermission(2))
                                        .executes(ctx -> cloneList(ctx.getSource()))
                                )
                                .then(Commands.literal("transfer").requires(src -> src.hasPermission(2))
                                        .then(Commands.argument("target", StringArgumentType.greedyString())
                                                .suggests(ExpansionDebugCommands::suggestCloneTargets)
                                                .executes(ctx -> cloneTransfer(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "target")
                                                ))
                                        )
                                )
                                .then(Commands.literal("set_ready").requires(src -> src.hasPermission(2))
                                        .then(Commands.argument("target", StringArgumentType.greedyString())
                                                .suggests(ExpansionDebugCommands::suggestCloneTargets)
                                                .executes(ctx -> cloneSetReady(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "target")
                                                ))
                                        )
                                )
                        )
        );
    }

    private static List<Supplier<? extends Item>> engineerPreset() {
        return List.of(
                ModItems.BASECYBERWARE_CYBEREYES,
                ExpansionItems.EYEUPGRADES_ENGINEERLENS,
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
                ExpansionItems.HEARTUPGRADES_EMERGENCY_DEFIBRILLATOR,
                ExpansionItems.ORGANSUPGRADES_ALCHEMICALDISTILLER,
                ModItems.ORGANSUPGRADES_DENSEBATTERY
        );
    }

    private static List<Supplier<? extends Item>> fullborgPreset() {
        return List.of(
                ModItems.SKINUPGRADES_METALPLATING,
                ExpansionItems.LUNGSUPGRADES_HYDRAULIC_MODULE,
                ExpansionItems.MUSCLEUPGRADES_HYDRAULIC_MUSCULATURE,
                ExpansionItems.LEGUPGRADES_HEAVY_LEGS,
                ExpansionItems.LEGUPGRADES_HEAVY_LEGS,
                ExpansionItems.BRAINUPGRADES_BRAIN_FILTER,
                ExpansionItems.BRAINUPGRADES_FARADAY_CIRCUIT,
                ModItems.ORGANSUPGRADES_DENSEBATTERY
        );
    }

    private static @Nullable List<Supplier<? extends Item>> resolvePreset(String presetName) {
        return switch (presetName.toLowerCase(Locale.ROOT)) {
            case "engineer" -> engineerPreset();
            case "miner" -> minerPreset();
            case "combat" -> combatPreset();
            case "fullborg" -> fullborgPreset();
            default -> null;
        };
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
            ItemStack stack = new ItemStack(item);
            // Multi-slot organ replacements (e.g. Heavy Legs on LLEG/RLEG) must use contextual
            // getReplacedOrgans(stack, slot) rather than PlayerCyberwareData.commandInstall's no-arg call,
            // which would otherwise wipe the opposite leg when installing each side.
            boolean multiSlotReplacement = item instanceof ICyberwareItem cw
                    && cw.replacesOrgan()
                    && cw.getReplacedOrgans() != null
                    && cw.getReplacedOrgans().size() > 1;
            boolean ok = multiSlotReplacement
                    ? installPresetItemHeadless(data, stack, player)
                    : data.commandInstall(player, stack);
            if (ok) {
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
        HeavyChromeEvents.resetAndRecomputeForBodySwitch(player);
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

    /* ---------------- STAGE 4C CLONE COMMANDS ---------------- */

    private static int cloneCreate(CommandSourceStack src, String rawName, @Nullable String presetArg)
            throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = player.getServer();
        if (server == null) {
            src.sendFailure(Component.literal("Server instance is unavailable."));
            return 0;
        }

        String normalizedPreset = null;
        List<Supplier<? extends Item>> preset = null;
        if (presetArg != null && !presetArg.isBlank()) {
            normalizedPreset = presetArg.toLowerCase(Locale.ROOT);
            preset = resolvePreset(normalizedPreset);
            if (preset == null) {
                src.sendFailure(Component.literal("Unknown preset '" + presetArg
                        + "'. Valid presets: engineer, miner, combat, fullborg."));
                return 0;
            }
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        BlockPos capsulePos = findLookedAtCapsule(player, level);
        boolean placedNew = false;

        if (capsulePos != null) {
            if (!CloningCapsuleBlock.isValidCapsule(level, capsulePos)
                    || !(level.getBlockEntity(capsulePos) instanceof CloningCapsuleBlockEntity existingBe)) {
                src.sendFailure(Component.literal("Target Cloning Capsule is incomplete or missing its block entity."));
                return 0;
            }
            if (isCapsuleOccupied(registry, level, capsulePos, existingBe)) {
                src.sendFailure(Component.literal(
                        "That Cloning Capsule already holds a non-destroyed clone body. Look at an empty capsule or air."));
                return 0;
            }
            existingBe.setOwnerUuid(player.getUUID());
        } else {
            capsulePos = findSafeCapsulePlacementPos(player, level);
            if (capsulePos == null) {
                src.sendFailure(Component.literal(
                        "Could not find a safe 2-block vertical air spot in front of you to place a Cloning Capsule."));
                return 0;
            }
            Direction facing = player.getDirection().getOpposite();
            BlockState lowerState = CloneBlocks.CLONE_CAPSULE.get().defaultBlockState()
                    .setValue(CloningCapsuleBlock.FACING, facing)
                    .setValue(CloningCapsuleBlock.HALF, DoubleBlockHalf.LOWER);
            BlockState upperState = lowerState.setValue(CloningCapsuleBlock.HALF, DoubleBlockHalf.UPPER);
            level.setBlock(capsulePos, lowerState, Block.UPDATE_ALL);
            level.setBlock(capsulePos.above(), upperState, Block.UPDATE_ALL);
            if (!(level.getBlockEntity(capsulePos) instanceof CloningCapsuleBlockEntity newBe)) {
                src.sendFailure(Component.literal("Failed to initialize Cloning Capsule block entity at "
                        + formatPos(capsulePos) + "."));
                return 0;
            }
            newBe.setOwnerUuid(player.getUUID());
            placedNew = true;
        }

        if (!(level.getBlockEntity(capsulePos) instanceof CloningCapsuleBlockEntity capsuleBe)) {
            src.sendFailure(Component.literal("Cloning Capsule block entity is missing at "
                    + formatPos(capsulePos) + "."));
            return 0;
        }

        PlayerCyberwareData cloneData = new PlayerCyberwareData();
        cloneData.resetToDefaultOrgans();

        int installed = 0;
        int skipped = 0;
        if (preset != null) {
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
                if (installPresetItemHeadless(cloneData, new ItemStack(item))) {
                    installed++;
                } else {
                    skipped++;
                }
            }
        }
        cloneData.recomputeHumanityBaseFromInstalled();

        // Unbind any stale DESTROYED records at this capsule coordinate so syncWithRegistry binds the new body.
        Optional<CloneRegistrySavedData.CapsuleBodyMatch> staleOpt;
        while ((staleOpt = registry.findBodyAtCapsule(level.dimension(), capsulePos)).isPresent()) {
            CloneRegistrySavedData.CapsuleBodyMatch stale = staleOpt.get();
            if (stale.body().status() != CloneBodyStatus.DESTROYED) {
                break;
            }
            registry.upsertBody(stale.ownerId(), stale.body().withLocation(stale.body().dimension(), null));
        }

        UUID bodyId = UUID.randomUUID();
        CloneBodyRecord record = new CloneBodyRecord(
                bodyId,
                rawName,
                level.dimension(),
                capsulePos,
                cloneData.serializeNBT(level.registryAccess()),
                new CompoundTag(),
                20.0F,
                CloneBodyRecord.MAX_FOOD_LEVEL,
                5.0F,
                CloneBodyStatus.READY,
                CloneBodyRecord.MAX_GROWTH,
                System.currentTimeMillis()
        );
        registry.upsertBody(player.getUUID(), record);

        if (capsuleBe.getEnergyStorage() instanceof CloningCapsuleBlockEntity.CapsuleEnergyStorage energy) {
            energy.setEnergyInternal(energy.getMaxEnergyStored());
        }
        capsuleBe.syncWithRegistry(level);
        ExpansionPayloads.sendCloneList(player);

        String finalPresetLabel = (normalizedPreset == null) ? "none" : normalizedPreset;
        String finalPlacementLabel = placedNew ? "placed new capsule" : "used existing capsule";
        String finalDim = level.dimension().location().toString();
        String finalCoords = formatPos(capsulePos);
        int finalInstalled = installed;
        int finalSkipped = skipped;
        String presetSuffix = (preset == null)
                ? ""
                : " (" + finalInstalled + " installed, " + finalSkipped + " skipped)";

        src.sendSuccess(() -> Component.literal("Created READY clone '" + record.customName() + "' [")
                .append(formatBodyIdComponent(bodyId))
                .append(Component.literal("] (" + bodyId + "), preset=" + finalPresetLabel + presetSuffix
                        + ", " + finalPlacementLabel + " at " + finalDim + " " + finalCoords + ".")), true);
        return 1;
    }

    private static int cloneList(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        MinecraftServer server = player.getServer();
        if (server == null) {
            src.sendFailure(Component.literal("Server instance is unavailable."));
            return 0;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        List<CloneBodyRecord> bodies = registry.getBodies(player.getUUID());
        if (bodies.isEmpty()) {
            src.sendSuccess(() -> Component.literal("You have no registered clone bodies."), false);
            return 1;
        }

        UUID activeBodyId = registry.getActiveBodyId(player.getUUID()).orElse(null);
        int count = bodies.size();
        src.sendSuccess(() -> {
            MutableComponent msg = Component.literal("Clone bodies (" + count + "):");
            for (CloneBodyRecord record : bodies) {
                boolean isCurrentActive = record.bodyId().equals(activeBodyId);
                String posText = record.hasCapsulePos() ? formatPos(record.capsulePos()) : "none";
                ChatFormatting statusColor = switch (record.status()) {
                    case READY -> ChatFormatting.GREEN;
                    case GROWING -> ChatFormatting.YELLOW;
                    case ACTIVE -> ChatFormatting.AQUA;
                    case DESTROYED -> ChatFormatting.RED;
                };

                msg.append(Component.literal("\n- "))
                        .append(formatBodyIdComponent(record.bodyId()))
                        .append(Component.literal(" (" + record.bodyId() + ") "))
                        .append(Component.literal("'" + record.customName() + "'").withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(" ["))
                        .append(Component.literal(record.status().name()).withStyle(statusColor))
                        .append(Component.literal(isCurrentActive ? "*" : ""))
                        .append(Component.literal("] " + record.growthProgress() + "% | "
                                + record.dimension().location() + " @ " + posText));
            }
            return msg;
        }, false);
        return count;
    }

    private static int cloneTransfer(CommandSourceStack src, String rawTarget) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        MinecraftServer server = player.getServer();
        if (server == null) {
            src.sendFailure(Component.literal("Server instance is unavailable."));
            return 0;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        TargetResolution resolution = resolveBodyTarget(registry.getBodies(player.getUUID()), rawTarget);
        if (resolution.record() == null) {
            src.sendFailure(Component.literal(resolution.error()));
            return 0;
        }

        CloneBodyRecord target = resolution.record();
        CloneTransferResult result = CloneTransferService.getInstance().transferToBody(player, target.bodyId());
        ExpansionPayloads.sendCloneList(player);

        if (!result.isSuccess()) {
            src.sendFailure(Component.literal("Transfer to '" + target.customName() + "' ["
                    + shortId(target.bodyId()) + "] failed (" + result.status() + "): " + result.message()));
            return 0;
        }

        String posText = target.hasCapsulePos() ? formatPos(target.capsulePos()) : "unknown";
        src.sendSuccess(() -> Component.literal("Transferred consciousness to '" + target.customName() + "' [")
                .append(formatBodyIdComponent(target.bodyId()))
                .append(Component.literal("] at " + target.dimension().location() + " " + posText + ".")), true);
        return 1;
    }

    private static int cloneSetReady(CommandSourceStack src, String rawTarget) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        MinecraftServer server = player.getServer();
        if (server == null) {
            src.sendFailure(Component.literal("Server instance is unavailable."));
            return 0;
        }

        CloneRegistrySavedData registry = CloneRegistrySavedData.get(server);
        TargetResolution resolution = resolveBodyTarget(registry.getBodies(player.getUUID()), rawTarget);
        if (resolution.record() == null) {
            src.sendFailure(Component.literal(resolution.error()));
            return 0;
        }

        CloneBodyRecord record = resolution.record();
        if (record.status() == CloneBodyStatus.ACTIVE) {
            src.sendFailure(Component.literal("Cannot mark ACTIVE clone body '" + record.customName()
                    + "' [" + shortId(record.bodyId()) + "] as READY."));
            return 0;
        }
        if (record.status() == CloneBodyStatus.DESTROYED) {
            src.sendFailure(Component.literal("Cannot mark DESTROYED clone body '" + record.customName()
                    + "' [" + shortId(record.bodyId()) + "] as READY."));
            return 0;
        }

        CloneBodyRecord updated = record
                .withGrowthProgress(CloneBodyRecord.MAX_GROWTH, true)
                .withStatus(CloneBodyStatus.READY);
        registry.upsertBody(player.getUUID(), updated);

        BlockPos capsulePos = updated.capsulePos();
        if (capsulePos != null) {
            ServerLevel capsuleLevel = server.getLevel(updated.dimension());
            if (capsuleLevel != null && capsuleLevel.isInWorldBounds(capsulePos) && capsuleLevel.isLoaded(capsulePos)) {
                if (capsuleLevel.getBlockEntity(capsulePos) instanceof CloningCapsuleBlockEntity be) {
                    be.syncWithRegistry(capsuleLevel);
                }
            }
        }

        ExpansionPayloads.sendCloneList(player);

        String posText = (capsulePos != null) ? formatPos(capsulePos) : "none";
        src.sendSuccess(() -> Component.literal("Set clone body '" + updated.customName() + "' [")
                .append(formatBodyIdComponent(updated.bodyId()))
                .append(Component.literal("] to READY (100%) at "
                        + updated.dimension().location() + " " + posText + ".")), true);
        return 1;
    }

    private static CompletableFuture<Suggestions> suggestCloneTargets(
            CommandContext<CommandSourceStack> ctx,
            SuggestionsBuilder builder
    ) {
        ServerPlayer player = ctx.getSource().getPlayer();
        MinecraftServer server = ctx.getSource().getServer();
        if (player == null || server == null) {
            return builder.buildFuture();
        }
        List<CloneBodyRecord> bodies = CloneRegistrySavedData.get(server).getBodies(player.getUUID());
        List<String> suggestions = new ArrayList<>(bodies.size() * 2);
        for (CloneBodyRecord body : bodies) {
            if (body.status() != CloneBodyStatus.DESTROYED) {
                suggestions.add(body.customName());
                suggestions.add(shortId(body.bodyId()));
            }
        }
        for (CloneBodyRecord body : bodies) {
            if (body.status() == CloneBodyStatus.DESTROYED) {
                suggestions.add(shortId(body.bodyId()));
            }
        }
        return SharedSuggestionProvider.suggest(suggestions, builder);
    }

    private static @Nullable BlockPos findLookedAtCapsule(ServerPlayer player, ServerLevel level) {
        HitResult hit = player.pick(CAPSULE_PICK_DISTANCE, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(CloneBlocks.CLONE_CAPSULE.get())) {
            return null;
        }
        if (state.hasProperty(CloningCapsuleBlock.HALF)
                && state.getValue(CloningCapsuleBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.below();
        }
        return pos.immutable();
    }

    private static @Nullable BlockPos findSafeCapsulePlacementPos(ServerPlayer player, ServerLevel level) {
        Direction lookDir = player.getDirection();
        BlockPos origin = player.blockPosition();
        int[] forwardOffsets = {2, 3, 1};
        int[] verticalOffsets = {0, 1, -1, 2, -2};
        for (int forward : forwardOffsets) {
            BlockPos base = origin.relative(lookDir, forward);
            for (int dy : verticalOffsets) {
                BlockPos candidate = base.offset(0, dy, 0);
                if (isTwoBlockAirSpace(level, candidate)) {
                    return candidate.immutable();
                }
            }
        }
        return null;
    }

    private static boolean isTwoBlockAirSpace(ServerLevel level, BlockPos lowerPos) {
        BlockPos upperPos = lowerPos.above();
        return level.isInWorldBounds(lowerPos)
                && level.isInWorldBounds(upperPos)
                && level.getBlockState(lowerPos).isAir()
                && level.getBlockState(upperPos).isAir();
    }

    private static boolean isCapsuleOccupied(
            CloneRegistrySavedData registry,
            ServerLevel level,
            BlockPos capsulePos,
            CloningCapsuleBlockEntity be
    ) {
        UUID beOwner = be.getOwnerUuid();
        UUID beBody = be.getStoredBodyId();
        if (beOwner != null && beBody != null) {
            Optional<CloneBodyRecord> bound = registry.getBody(beOwner, beBody);
            if (bound.isPresent() && bound.get().status() != CloneBodyStatus.DESTROYED) {
                return true;
            }
        }
        Optional<CloneRegistrySavedData.CapsuleBodyMatch> match =
                registry.findBodyAtCapsule(level.dimension(), capsulePos);
        return match.isPresent() && match.get().body().status() != CloneBodyStatus.DESTROYED;
    }

    private record TargetResolution(@Nullable CloneBodyRecord record, @Nullable String error) {
    }

    private static TargetResolution resolveBodyTarget(List<CloneBodyRecord> bodies, String rawTarget) {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return new TargetResolution(null, "Clone target cannot be empty.");
        }
        if (bodies.isEmpty()) {
            return new TargetResolution(null, "You have no registered clone bodies.");
        }

        // 1. Exact UUID match.
        try {
            UUID parsed = UUID.fromString(target);
            for (CloneBodyRecord body : bodies) {
                if (body.bodyId().equals(parsed)) {
                    return new TargetResolution(body, null);
                }
            }
        } catch (IllegalArgumentException ignored) {
            // Not a full UUID; fall through to prefix/name matching.
        }

        String lower = target.toLowerCase(Locale.ROOT);

        // 2. UUID prefix match (prefer non-destroyed).
        List<CloneBodyRecord> prefixMatches = new ArrayList<>();
        for (CloneBodyRecord body : bodies) {
            if (body.bodyId().toString().toLowerCase(Locale.ROOT).startsWith(lower)) {
                prefixMatches.add(body);
            }
        }
        if (!prefixMatches.isEmpty()) {
            return pickSinglePreferred(prefixMatches, "UUID prefix '" + target + "'");
        }

        // 3. Case-insensitive custom name match (prefer non-destroyed).
        List<CloneBodyRecord> nameMatches = new ArrayList<>();
        for (CloneBodyRecord body : bodies) {
            if (body.customName().equalsIgnoreCase(target)) {
                nameMatches.add(body);
            }
        }
        if (!nameMatches.isEmpty()) {
            return pickSinglePreferred(nameMatches, "name '" + target + "'");
        }

        return new TargetResolution(null, "No clone body found matching '" + target + "'.");
    }

    private static TargetResolution pickSinglePreferred(List<CloneBodyRecord> matches, String descriptor) {
        List<CloneBodyRecord> alive = new ArrayList<>(matches.size());
        for (CloneBodyRecord record : matches) {
            if (record.status() != CloneBodyStatus.DESTROYED) {
                alive.add(record);
            }
        }
        List<CloneBodyRecord> pool = alive.isEmpty() ? matches : alive;
        if (pool.size() == 1) {
            return new TargetResolution(pool.get(0), null);
        }
        return new TargetResolution(null, "Ambiguous clone target for " + descriptor + " (" + pool.size()
                + " matches). Use a longer UUID prefix.");
    }

    private record SlotTarget(CyberwareSlot slot, int index) {
    }

    private static boolean installPresetItemHeadless(PlayerCyberwareData data, ItemStack stack) {
        return installPresetItemHeadless(data, stack, null);
    }

    private static boolean installPresetItemHeadless(PlayerCyberwareData data, ItemStack stack, @Nullable ServerPlayer player) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (!(stack.getItem() instanceof ICyberwareItem cw)) {
            return false;
        }

        ItemStack installStack = stack.copy();
        installStack.setCount(1);

        SlotTarget target = findInstallTarget(data, installStack, cw);
        if (target == null) {
            return false;
        }

        if (CustomCyberwareItem.getReplacement(installStack, target.slot()) != null) {
            InstalledCyberware removed = data.remove(target.slot(), target.index());
            if (player != null && removed != null && removed.getItem().getItem() instanceof ICyberwareItem replaced) {
                replaced.onRemoved(player, removed.getItem());
            }
        } else if (cw.replacesOrgan(installStack, target.slot())) {
            Set<CyberwareSlot> replacedOrgans = cw.getReplacedOrgans(installStack, target.slot());
            if (replacedOrgans != null) {
                TagKey<Item> replacedTag = cw.getReplacedOrganItemTag(installStack, target.slot());
                for (CyberwareSlot replaced : replacedOrgans) {
                    if (replaced == target.slot()) {
                        InstalledCyberware atTarget = data.get(target.slot(), target.index());
                        if (atTarget != null && atTarget.getItem() != null && !atTarget.getItem().isEmpty()) {
                            InstalledCyberware removed = data.remove(target.slot(), target.index());
                            if (player != null && removed != null && removed.getItem().getItem() instanceof ICyberwareItem oldCw) {
                                oldCw.onRemoved(player, removed.getItem());
                            }
                            continue;
                        }
                    }
                    removeFirstMatchingInSlot(player, data, replaced, replacedTag);
                }
            }
        }

        InstalledCyberware installed = new InstalledCyberware(
                installStack,
                target.slot(),
                target.index(),
                cw.getHumanityCost(installStack)
        );
        installed.setPowered(true);
        data.set(target.slot(), target.index(), installed);
        if (player != null) {
            cw.onInstalled(player, installed.getItem());
        }
        return true;
    }

    private static @Nullable SlotTarget findInstallTarget(
            PlayerCyberwareData data,
            ItemStack stack,
            ICyberwareItem cw
    ) {
        if (cw.replacesOrgan()) {
            // Iterate in deterministic slot order (preferring LLEG before RLEG) so bilateral replacements
            // like Heavy Legs install cleanly into both legs instead of depending on Set iteration order.
            CyberwareSlot[] preferredOrder = new CyberwareSlot[]{CyberwareSlot.LLEG, CyberwareSlot.RLEG};
            for (CyberwareSlot slot : preferredOrder) {
                if (cw.supportsSlot(stack, slot)
                        && cw.replacesOrgan(stack, slot)
                        && cw.getReplacedOrgans(stack, slot).contains(slot)) {
                    SlotTarget target = findReplacementOrSpaceInSlotGroup(data, stack, cw, slot);
                    if (target != null) {
                        return target;
                    }
                }
            }
            for (CyberwareSlot slot : CyberwareSlot.values()) {
                if (slot == CyberwareSlot.LLEG || slot == CyberwareSlot.RLEG) {
                    continue;
                }
                if (cw.supportsSlot(stack, slot)
                        && cw.replacesOrgan(stack, slot)
                        && cw.getReplacedOrgans(stack, slot).contains(slot)) {
                    SlotTarget target = findReplacementOrSpaceInSlotGroup(data, stack, cw, slot);
                    if (target != null) {
                        return target;
                    }
                }
            }
        }
        for (CyberwareSlot slot : CyberwareSlot.values()) {
            if (!cw.supportsSlot(stack, slot)) {
                continue;
            }
            SlotTarget target = findFirstValidSpaceInSlotGroup(data, stack, cw, slot);
            if (target != null) {
                return target;
            }
        }
        return null;
    }

    private static @Nullable SlotTarget findReplacementOrSpaceInSlotGroup(
            PlayerCyberwareData data,
            ItemStack incoming,
            ICyberwareItem cw,
            CyberwareSlot slot
    ) {
        InstalledCyberware[] arr = data.getAll().get(slot);
        if (arr == null || incoming == null || incoming.isEmpty()) {
            return null;
        }
        int max = Math.max(1, cw.maxStacksPerSlotType(incoming, slot));
        int already = 0;
        for (InstalledCyberware installed : arr) {
            if (installed == null) {
                continue;
            }
            ItemStack st = installed.getItem();
            if (st != null && !st.isEmpty() && CustomCyberwareItem.isSameImplant(st, incoming)) {
                already++;
            }
        }
        if (already >= max) {
            return null;
        }

        TagKey<Item> replacedTag = cw.getReplacedOrganItemTag(incoming, slot);
        if (replacedTag != null) {
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null) {
                    continue;
                }
                ItemStack st = installed.getItem();
                if (st != null && !st.isEmpty() && st.is(replacedTag)
                        && !CustomCyberwareItem.isSameImplant(st, incoming)) {
                    return new SlotTarget(slot, i);
                }
            }
        }
        return findFirstValidSpaceInSlotGroup(data, incoming, cw, slot);
    }

    private static @Nullable SlotTarget findFirstValidSpaceInSlotGroup(
            PlayerCyberwareData data,
            ItemStack incoming,
            ICyberwareItem cw,
            CyberwareSlot slot
    ) {
        InstalledCyberware[] arr = data.getAll().get(slot);
        if (arr == null || incoming == null || incoming.isEmpty()) {
            return null;
        }

        if (cw instanceof CustomCyberwareItem custom) {
            var replacement = CustomCyberwareItem.getReplacement(incoming, slot);
            if (replacement != null) {
                int index = custom.findReplacementPosition(incoming, arr, replacement);
                return index < 0 ? null : new SlotTarget(slot, index);
            }
        }

        int max = Math.max(1, cw.maxStacksPerSlotType(incoming, slot));
        int already = 0;
        for (InstalledCyberware installed : arr) {
            if (installed == null) {
                continue;
            }
            ItemStack st = installed.getItem();
            if (st != null && !st.isEmpty() && CustomCyberwareItem.isSameImplant(st, incoming)) {
                already++;
            }
        }
        if (already >= max) {
            return null;
        }

        for (int i = 0; i < arr.length; i++) {
            InstalledCyberware installed = arr[i];
            if (installed == null || installed.getItem() == null || installed.getItem().isEmpty()) {
                return new SlotTarget(slot, i);
            }
        }
        return null;
    }

    private static void removeFirstMatchingInSlot(
            @Nullable ServerPlayer player,
            PlayerCyberwareData data,
            CyberwareSlot slot,
            @Nullable TagKey<Item> preferredTag
    ) {
        InstalledCyberware[] arr = data.getAll().get(slot);
        if (arr == null) {
            return;
        }
        if (preferredTag != null) {
            for (int i = 0; i < arr.length; i++) {
                InstalledCyberware installed = arr[i];
                if (installed == null) {
                    continue;
                }
                ItemStack st = installed.getItem();
                if (st != null && !st.isEmpty() && st.is(preferredTag)) {
                    InstalledCyberware removed = data.remove(slot, i);
                    if (player != null && removed != null && removed.getItem().getItem() instanceof ICyberwareItem oldCw) {
                        oldCw.onRemoved(player, removed.getItem());
                    }
                    return;
                }
            }
        }
        for (int i = 0; i < arr.length; i++) {
            InstalledCyberware installed = arr[i];
            if (installed == null) {
                continue;
            }
            ItemStack st = installed.getItem();
            if (st != null && !st.isEmpty()) {
                InstalledCyberware removed = data.remove(slot, i);
                if (player != null && removed != null && removed.getItem().getItem() instanceof ICyberwareItem oldCw) {
                    oldCw.onRemoved(player, removed.getItem());
                }
                return;
            }
        }
    }

    private static MutableComponent formatBodyIdComponent(UUID bodyId) {
        String full = bodyId.toString();
        return Component.literal(shortId(bodyId)).withStyle(style -> style
                .withColor(ChatFormatting.GOLD)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(full + "\nClick to copy")))
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, full)));
    }

    private static String shortId(UUID bodyId) {
        String full = bodyId.toString();
        return full.length() >= 8 ? full.substring(0, 8) : full;
    }

    private static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
