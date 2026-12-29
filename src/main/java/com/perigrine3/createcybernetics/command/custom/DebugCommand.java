package com.perigrine3.createcybernetics.command.custom;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.api.ICyberwareItem;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.perigrine3.createcybernetics.common.damage.ModDamageTypes;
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
