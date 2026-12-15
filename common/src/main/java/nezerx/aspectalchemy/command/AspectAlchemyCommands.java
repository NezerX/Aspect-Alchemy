package nezerx.aspectalchemy.command;

import com.mojang.brigadier.CommandDispatcher;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import nezerx.aspectalchemy.data.AspectAlchemyData;
import nezerx.aspectalchemy.data.DiscoverySavedData;
import nezerx.aspectalchemy.network.AspectAlchemyNetworking;

import java.util.Collection;

public final class AspectAlchemyCommands {
    private AspectAlchemyCommands() {}

    public static void register() {
        CommandRegistrationEvent.EVENT.register((dispatcher, registry, selection) ->
                registerCommands(dispatcher, registry));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
        dispatcher.register(Commands.literal("aspectalchemy")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(Commands.literal("discovery")
                        .then(Commands.literal("grant")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> grantAll(
                                                ctx.getSource(),
                                                EntityArgument.getPlayers(ctx, "targets")))
                                        .then(Commands.argument("item", ItemArgument.item())
                                                .executes(ctx -> grantItem(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        ItemArgument.getItem(ctx, "item").item().value())))))
                        .then(Commands.literal("revoke")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .then(Commands.argument("item", ItemArgument.item())
                                                .executes(ctx -> revokeItem(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayers(ctx, "targets"),
                                                        ItemArgument.getItem(ctx, "item").item().value())))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("targets", EntityArgument.players())
                                        .executes(ctx -> resetAll(
                                                ctx.getSource(),
                                                EntityArgument.getPlayers(ctx, "targets")))))));
    }

    private static int grantAll(CommandSourceStack source, Collection<ServerPlayer> targets) {
        DiscoverySavedData data = DiscoverySavedData.get(source.getServer());
        for (ServerPlayer player : targets) {
            data.grantAll(player);
            AspectAlchemyNetworking.sendFullDiscoverySync(player);
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.aspectalchemy.discovery.grant_all", targets.size()), true);
        return targets.size();
    }

    private static int grantItem(CommandSourceStack source, Collection<ServerPlayer> targets, Item item) {
        if (!AspectAlchemyData.hasAspects(item)) {
            source.sendFailure(Component.translatable(
                    "commands.aspectalchemy.discovery.no_aspects",
                    BuiltInRegistries.ITEM.getKey(item).toString()));
            return 0;
        }
        DiscoverySavedData data = DiscoverySavedData.get(source.getServer());
        for (ServerPlayer player : targets) {
            data.grantItem(player, item);
            AspectAlchemyNetworking.sendFullDiscoverySync(player);
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.aspectalchemy.discovery.grant_item",
                new ItemStack(item).getHoverName(), targets.size()), true);
        return targets.size();
    }

    private static int revokeItem(CommandSourceStack source, Collection<ServerPlayer> targets, Item item) {
        DiscoverySavedData data = DiscoverySavedData.get(source.getServer());
        for (ServerPlayer player : targets) {
            data.revokeItem(player, item);
            AspectAlchemyNetworking.sendFullDiscoverySync(player);
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.aspectalchemy.discovery.revoke_item",
                new ItemStack(item).getHoverName(), targets.size()), true);
        return targets.size();
    }

    private static int resetAll(CommandSourceStack source, Collection<ServerPlayer> targets) {
        DiscoverySavedData data = DiscoverySavedData.get(source.getServer());
        for (ServerPlayer player : targets) {
            data.revokeAll(player);
            AspectAlchemyNetworking.sendFullDiscoverySync(player);
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.aspectalchemy.discovery.reset", targets.size()), true);
        return targets.size();
    }
}
