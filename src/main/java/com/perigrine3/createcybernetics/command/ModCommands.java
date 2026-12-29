package com.perigrine3.createcybernetics.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.command.custom.CyberneticsCommand;
import com.perigrine3.createcybernetics.command.custom.DebugCommand;
import com.perigrine3.createcybernetics.common.cyberware.CustomCyberwareRegistry;
import com.perigrine3.createcybernetics.common.datashard.CustomDatashard;
import com.perigrine3.createcybernetics.item.cyberware.CustomCyberwareItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class ModCommands {
    private ModCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CyberneticsCommand.register(event.getDispatcher(), event.getBuildContext());
        DebugCommand.register(event.getDispatcher(), event.getBuildContext());
        event.getDispatcher().register(Commands.literal("cybernetics")
                .then(Commands.literal("give_custom").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("id", ResourceLocationArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                context.getSource().registryAccess().registryOrThrow(CustomCyberwareRegistry.KEY).keySet(),
                                                builder))
                                        .executes(ModCommands::giveCustomCyberware))))
                .then(Commands.literal("give_datashard").requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("id", ResourceLocationArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                context.getSource().registryAccess().registryOrThrow(CustomDatashard.KEY).keySet(),
                                                builder))
                                        .executes(ModCommands::giveDatashard)))));
    }

    private static int giveCustomCyberware(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var source = context.getSource();
        var player = EntityArgument.getPlayer(context, "player");
        var id = ResourceLocationArgument.getId(context, "id");
        var definition = source.registryAccess().registryOrThrow(CustomCyberwareRegistry.KEY).get(id);
        if (definition == null) {
            source.sendFailure(Component.literal("Unknown cyberware definition " + id));
            return 0;
        }

        var stack = CustomCyberwareItem.createStack(id, definition);
        if (!player.addItem(stack)) player.drop(stack, false);
        source.sendSuccess(() -> Component.literal("Gave " + definition.name() + " to ")
                .append(player.getDisplayName()), true);
        return 1;
    }

    private static int giveDatashard(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        var source = context.getSource();
        var player = EntityArgument.getPlayer(context, "player");
        var id = ResourceLocationArgument.getId(context, "id");
        var definition = source.registryAccess().registryOrThrow(CustomDatashard.KEY).get(id);
        if (definition == null) {
            source.sendFailure(Component.literal("Unknown datashard definition " + id));
            return 0;
        }

        var stack = definition.createStack();
        if (!player.addItem(stack)) player.drop(stack, false);
        source.sendSuccess(() -> Component.literal("Gave " + definition.title() + " to ")
                .append(player.getDisplayName()), true);
        return 1;
    }
}
