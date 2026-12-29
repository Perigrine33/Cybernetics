package com.perigrine3.createcybernetics.command.custom;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.damage.ModDamageTypes;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.util.ModTags;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class DebugCommand {
    private DebugCommand() {}

    private static final SuggestionProvider<CommandSourceStack> CYBERWARE_ITEM_SUGGESTIONS =
            (context, builder) -> SharedSuggestionProvider.suggestResource(
                    BuiltInRegistries.ITEM.entrySet().stream()
                            .filter(e -> CreateCybernetics.MODID.equals(e.getKey().location().getNamespace()))
                            .filter(e -> e.getValue() instanceof ICyberwareItem)
                            .map(e -> e.getKey().location())
                            .sorted(),
                    builder
            );

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext ctx) {
        dispatcher.register(Commands.literal("cc_debug").requires(src -> src.hasPermission(2))
                .then(Commands.literal("install")
                        .then(Commands.argument("implant_id", ItemArgument.item(ctx))
                                .suggests(CYBERWARE_ITEM_SUGGESTIONS)
                                .executes(c -> install(
                                        c.getSource(),
                                        ItemArgument.getItem(c, "implant_id").getItem()
                                ))
                        )
                )
                .then(Commands.literal("load_full_kit")
                        .executes(c -> loadFullKit(c.getSource()))
                )
                .then(Commands.literal("kill")
                        .then(Commands.literal("implant")
                                .executes(c -> killWithImplantDamage(c.getSource()))
                        )
                        .then(Commands.literal("external")
                                .executes(c -> killWithExternalDamage(c.getSource()))
                        )
                )
        );
    }

    private static boolean isCreateCyberneticsCyberwareItem(Item item) {
        if (!(item instanceof ICyberwareItem)) return false;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return key != null && CreateCybernetics.MODID.equals(key.getNamespace());
    }

    private static int install(CommandSourceStack src, Item item) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();

        if (!isCreateCyberneticsCyberwareItem(item)) {
            ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
            src.sendFailure(Component.literal("Item is not a createcybernetics implant: " + key));
            return 0;
        }

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            src.sendFailure(Component.literal("Player has no cyberware data attached."));
            return 0;
        }

        ItemStack stack = new ItemStack(item);
        if (!data.commandInstall(player, stack)) {
            src.sendFailure(Component.literal("Failed to install implant: " + BuiltInRegistries.ITEM.getKey(item)));
            return 0;
        }

        data.recomputeHumanityBaseFromInstalled(player);
        data.setDirty();
        ModAttachments.syncCyberware(player);

        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        src.sendSuccess(() -> Component.literal("Installed implant " + key + " on ")
                .append(player.getDisplayName()), true);
        return 1;
    }

    private static List<Supplier<? extends Item>> buildFullTestKit() {
        List<Supplier<? extends Item>> kit = new ArrayList<>();

        // Eyes (base replacing cyberware first, then visual/HUD upgrades)
        kit.add(ModItems.BASECYBERWARE_CYBEREYES);
        kit.add(ModItems.EYEUPGRADES_HUDJACK);
        kit.add(ModItems.EYEUPGRADES_TARGETING);
        kit.add(ModItems.WETWARE_GUARDIANEYE);

        // Brain (base cyberbrain first, then deck & 3D neural processor port)
        kit.add(ModItems.BRAINUPGRADES_CYBERBRAIN);
        kit.add(ModItems.BRAINUPGRADES_CYBERDECK);
        kit.add(ModItems.BRAINUPGRADES_NEURALPROCESSOR);

        // Heart
        kit.add(ModItems.HEARTUPGRADES_CYBERHEART);

        // Lungs (including 3D vampyres head vials)
        kit.add(ModItems.LUNGSUPGRADES_HYPEROXYGENATION);
        kit.add(ModItems.LUNGSUPGRADES_OXYGEN);
        kit.add(ModItems.LUNGSUPGRADES_VAMPYRES);

        // Organs (power generation + high-capacity battery to prevent cyberheart softlock)
        kit.add(ModItems.ORGANSUPGRADES_MAGICCATALYST);
        kit.add(ModItems.ORGANSUPGRADES_CREATIVEBATTERY);

        // Skin (visual plating + solar energy generation)
        kit.add(ModItems.SKINUPGRADES_METALPLATING);
        kit.add(ModItems.SKINUPGRADES_SOLARSKIN);

        // Muscle
        kit.add(ModItems.MUSCLEUPGRADES_SYNTHMUSCLE);

        // Bone (base linear frame first, then bone upgrades + optional elytra when caelus is loaded)
        kit.add(ModItems.BASECYBERWARE_LINEARFRAME);
        kit.add(ModItems.BONEUPGRADES_BONELACING);
        kit.add(ModItems.BONEUPGRADES_SANDEVISTAN);
        if (ModItems.BONEUPGRADES_ELYTRA != null) {
            kit.add(ModItems.BONEUPGRADES_ELYTRA);
        }

        // Arms (both cyberarms + 3D visual attachments on RARM for attached vs bare comparison)
        kit.add(ModItems.BASECYBERWARE_RIGHTARM);
        kit.add(ModItems.BASECYBERWARE_LEFTARM);
        kit.add(ModItems.ARMUPGRADES_MANTISBLADE_TITANIUM);
        kit.add(ModItems.ARMUPGRADES_DRILLFIST);
        kit.add(ModItems.ARMUPGRADES_ARMCANNON);

        // Legs (both cyberlegs + 3D visual attachments on RLEG for attached vs bare comparison)
        kit.add(ModItems.BASECYBERWARE_RIGHTLEG);
        kit.add(ModItems.BASECYBERWARE_LEFTLEG);
        kit.add(ModItems.LEGUPGRADES_OCELOTPAWS);
        kit.add(ModItems.LEGUPGRADES_PROPELLERS);
        kit.add(ModItems.LEGUPGRADES_SPURS);

        return kit;
    }

    private static int loadFullKit(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();

        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        if (data == null) {
            src.sendFailure(Component.literal("Player has no cyberware data attached."));
            return 0;
        }

        List<Supplier<? extends Item>> kit = buildFullTestKit();
        int installed = 0;
        int skipped = 0;

        for (Supplier<? extends Item> ref : kit) {
            if (ref == null) {
                skipped++;
                continue;
            }
            Item item = ref.get();
            if (item == null || !isCreateCyberneticsCyberwareItem(item)) {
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
        data.setDirty();
        ModAttachments.syncCyberware(player);

        int installedCount = installed;
        int skippedCount = skipped;
        int totalCount = kit.size();
        src.sendSuccess(() -> Component.literal("Loaded full test kit on ")
                .append(player.getDisplayName())
                .append(Component.literal(": " + installedCount + " installed, " + skippedCount + " skipped (already installed or slot full), " + totalCount + " total.")), true);
        return installedCount;
    }

    private static int killWithImplantDamage(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        Registry<DamageType> registry = player.serverLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);

        Holder<DamageType> damageTypeHolder = registry.getTag(ModTags.DamageTypes.IMPLANT_CAUSED)
                .filter(tag -> tag.size() > 0)
                .map(tag -> tag.get(0))
                .orElseGet(() -> registry.getHolderOrThrow(ModDamageTypes.CYBERWARE_REJECTION));

        DamageSource damageSource = new DamageSource(damageTypeHolder);
        return applyLethalDamage(src, player, damageSource, "implant");
    }

    private static int killWithExternalDamage(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer player = src.getPlayerOrException();
        DamageSource damageSource = player.damageSources().fall();
        return applyLethalDamage(src, player, damageSource, "external");
    }

    private static int applyLethalDamage(CommandSourceStack src, ServerPlayer player, DamageSource damageSource, String mode) {
        String damageTypeId = damageSource.typeHolder()
                .unwrapKey()
                .map(key -> key.location().toString())
                .orElse("unknown");

        player.hurt(damageSource, Float.MAX_VALUE);
        if (player.isAlive()) {
            player.getCombatTracker().recordDamage(damageSource, player.getMaxHealth());
            player.setHealth(0.0F);
            player.die(damageSource);
        }

        src.sendSuccess(() -> Component.literal("Killed ")
                .append(player.getDisplayName())
                .append(Component.literal(" via " + mode + " damage (" + damageTypeId + ").")), true);
        return 1;
    }
}
