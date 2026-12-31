package io.github.minecraftwithai.japi.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.api.Cooldowns;
import io.github.minecraftwithai.japi.api.Effects;
import io.github.minecraftwithai.japi.api.ExperienceResult;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.Nodes;
import io.github.minecraftwithai.japi.api.PathResult;
import io.github.minecraftwithai.japi.api.Powers;
import io.github.minecraftwithai.japi.api.Progression;
import io.github.minecraftwithai.japi.api.ReserveView;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.Trees;
import io.github.minecraftwithai.japi.api.UseResult;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.MasteryDefinition;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** {@code /japi}: looks at the progress of a player and changes it, for who runs the server and for tests. */
public final class JapiCommand {
    private static final ResourceLocation COMMAND_SOURCE = ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "command");
    private static final DynamicCommandExceptionType PATH_FAILED = new DynamicCommandExceptionType(result ->
            Component.translatable("commands.japi.path." + ((PathResult) result).name().toLowerCase(Locale.ROOT)));
    private static final DynamicCommandExceptionType NODE_FAILED =
            new DynamicCommandExceptionType(result -> ((NodeResult) result).message());
    private static final DynamicCommandExceptionType USE_FAILED = new DynamicCommandExceptionType(Component.class::cast);
    private static final SimpleCommandExceptionType NOT_ON =
            new SimpleCommandExceptionType(Component.translatable("commands.japi.not_on"));
    private static final SimpleCommandExceptionType NOT_IN_BAR =
            new SimpleCommandExceptionType(Component.translatable("commands.japi.not_in_bar"));
    private static final SimpleCommandExceptionType NOT_IN_PATH =
            new SimpleCommandExceptionType(Component.translatable("commands.japi.not_in_path"));
    private static final SimpleCommandExceptionType NO_RESERVE =
            new SimpleCommandExceptionType(Component.translatable("commands.japi.no_reserve"));
    private static final DynamicCommandExceptionType BAD_ID =
            new DynamicCommandExceptionType(text -> Component.translatable("commands.japi.bad_id", text));

    private static final SuggestionProvider<CommandSourceStack> PATHS = (context, builder) ->
            SharedSuggestionProvider.suggestResource(DefinitionLoader.current().paths().stream().map(PathDefinition::id), builder);
    private static final SuggestionProvider<CommandSourceStack> MASTERIES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(DefinitionLoader.current().masteries().stream().map(MasteryDefinition::id), builder);

    private static final SuggestionProvider<CommandSourceStack> NODES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(DefinitionLoader.current().nodes().stream().map(NodeDefinition::id), builder);
    private static final SuggestionProvider<CommandSourceStack> RESERVES = (context, builder) ->
            SharedSuggestionProvider.suggestResource(DefinitionLoader.current().reserves().stream().map(ReserveDefinition::id), builder);

    private JapiCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("japi").requires(source -> source.hasPermission(2))
                .then(Commands.literal("info").then(player()
                        .executes(context -> info(context, target(context)))))
                .then(Commands.literal("enter").then(player().then(id("path", PATHS)
                        .executes(context -> enter(context, List.of()))
                        .then(Commands.argument("order", StringArgumentType.greedyString())
                                .executes(context -> enter(context, order(context)))))))
                .then(Commands.literal("leave").then(player().then(id("path", PATHS).executes(JapiCommand::leave))))
                .then(Commands.literal("order").then(player().then(id("path", PATHS)
                        .then(Commands.argument("order", StringArgumentType.greedyString()).executes(JapiCommand::reorder)))))
                .then(Commands.literal("level").then(player().then(id("mastery", MASTERIES)
                        .then(Commands.argument("level", IntegerArgumentType.integer(0, MasteryDefinition.MAX_LEVEL))
                                .executes(JapiCommand::level)))))
                .then(Commands.literal("node")
                        .then(node("discover", (player, node) -> Nodes.discover(player, node) ? NodeResult.DONE : NodeResult.ALREADY))
                        .then(node("learn", Nodes::learn))
                        .then(node("give", (player, node) -> Nodes.give(player, node) ? NodeResult.DONE : NodeResult.ALREADY))
                        .then(node("prepare", Nodes::prepare))
                        .then(node("collect", Nodes::collect))
                        .then(node("forget", (player, node) -> Nodes.forget(player, node) ? NodeResult.DONE : NodeResult.NOT_LEARNED)))
                .then(Commands.literal("power")
                        .then(Commands.literal("use").then(player().then(id("node", NODES).executes(JapiCommand::use))))
                        .then(Commands.literal("stop").then(player().then(id("node", NODES).executes(JapiCommand::stop)))))
                .then(Commands.literal("bar").then(player().then(id("node", NODES)
                        .then(Commands.argument("place", IntegerArgumentType.integer(1, 100)).executes(JapiCommand::place)))))
                .then(Commands.literal("reserve").then(player().then(id("reserve", RESERVES)
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0, 1e9))
                                .executes(context -> reserve(context, id(context, "reserve")))
                                .then(Commands.argument("key", ResourceLocationArgument.id())
                                        .executes(context -> reserve(context, id(context, "key"))))))))
                .then(Commands.literal("tree").then(player().then(id("path", PATHS).executes(JapiCommand::tree))))
                .then(Commands.literal("effect").then(Commands.argument("effect", ResourceLocationArgument.id())
                        .executes(context -> effect(context, 1))
                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 72000))
                                .executes(context -> effect(context, IntegerArgumentType.getInteger(context, "ticks"))))))
                .then(Commands.literal("ready").then(player().executes(JapiCommand::ready)))
                .then(Commands.literal("xp").then(player().then(id("mastery", MASTERIES)
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0, 1e9))
                                .executes(context -> experience(context, COMMAND_SOURCE))
                                .then(Commands.argument("source", ResourceLocationArgument.id())
                                        .executes(context -> experience(context, id(context, "source")))))))));
    }

    /** {@code /japi node <action> <player> <node>}. */
    private static LiteralArgumentBuilder<CommandSourceStack> node(
            String action, BiFunction<ServerPlayer, ResourceLocation, NodeResult> change) {
        return Commands.literal(action).then(player().then(id("node", NODES).executes(context -> {
            ServerPlayer player = target(context);
            ResourceLocation id = id(context, "node");
            NodeDefinition node = DefinitionLoader.current().node(id).orElse(null);
            NodeResult result = node == null ? NodeResult.UNKNOWN_NODE : change.apply(player, id);
            if (!result.done()) {
                throw NODE_FAILED.create(result);
            }
            return tell(context, 1, () -> Component.translatable("commands.japi.node." + action, player.getDisplayName(), node.name()));
        })));
    }

    private static int use(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        UseResult result = Powers.use(player, id(context, "node"));
        if (!result.done()) {
            throw USE_FAILED.create(result.reasons().get(0));
        }
        return tell(context, 1, () -> Component.translatable("commands.japi.power.use", player.getDisplayName(), nodeName(context)));
    }

    private static int stop(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        if (!Powers.stop(player, id(context, "node"))) {
            throw NOT_ON.create();
        }
        return tell(context, 1, () -> Component.translatable("commands.japi.power.stop", player.getDisplayName(), nodeName(context)));
    }

    /** Puts a power in a place of the bar, from 1. */
    private static int place(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation id = id(context, "node");
        int place = IntegerArgumentType.getInteger(context, "place");
        Optional<PathDefinition> path = DefinitionLoader.current().node(id)
                .flatMap(node -> DefinitionLoader.current().pathOf(node.mastery()));
        if (path.isEmpty() || !Powers.move(player, path.get().id(), id, place - 1)) {
            throw NOT_IN_BAR.create();
        }
        return tell(context, 1, () -> Component.translatable("commands.japi.bar", nodeName(context), place));
    }

    /** Of a node that exists. */
    private static Component nodeName(CommandContext<CommandSourceStack> context) {
        return DefinitionLoader.current().node(id(context, "node")).orElseThrow().name();
    }

    private static int info(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        List<ResourceLocation> paths = Progression.paths(player);
        if (paths.isEmpty()) {
            return tell(context, 0, () -> Component.translatable("commands.japi.info.none", player.getDisplayName()));
        }
        for (ResourceLocation path : paths) {
            tell(context, 0, () -> Component.translatable("commands.japi.info.path", player.getDisplayName(), pathName(path)));
            for (ResourceLocation mastery : Progression.order(player, path)) {
                MasteryView view = Progression.mastery(player, mastery).orElseThrow();
                tell(context, 0, () -> Component.translatable("commands.japi.info.mastery", masteryName(mastery),
                        view.activeLevel(), view.cap(), view.storedLevel(), (long) view.experience(), (long) view.needed()));
                Nodes.Budget points = Nodes.points(player, mastery);
                List<Component> prepared = Nodes.tree(player, mastery).stream().filter(NodeView::prepared)
                        .map(node -> DefinitionLoader.current().node(node.id()).orElseThrow().name()).toList();
                if (!prepared.isEmpty()) {
                    tell(context, 0, () -> Component.translatable("commands.japi.info.prepared", points.used(), points.total(),
                            ComponentUtils.formatList(prepared, Component.literal(", "))));
                }
            }
        }
        for (ResourceLocation reserve : Reserves.all(player)) {
            Reserves.get(player, reserve).ifPresent(view -> tell(context, 0, () -> Component.translatable(
                    "commands.japi.info.reserve", reserveName(reserve), number(view.value()), number(view.max()))));
            for (ResourceLocation key : Reserves.keys(player, reserve)) {
                Reserves.get(player, reserve, key).ifPresent(view -> tell(context, 0, () -> Component.translatable(
                        "commands.japi.info.keyed_reserve", reserveName(reserve), key.toString(), number(view.value()), number(view.max()))));
            }
        }
        return paths.size();
    }

    private static int reserve(CommandContext<CommandSourceStack> context, ResourceLocation key) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation reserve = id(context, "reserve");
        if (!Reserves.set(player, reserve, key, DoubleArgumentType.getDouble(context, "value"))) {
            throw NO_RESERVE.create();
        }
        ReserveView view = Reserves.get(player, reserve, key).orElseThrow();
        return tell(context, 1, () -> Component.translatable("commands.japi.reserve", player.getDisplayName(),
                reserveName(reserve), number(view.value()), number(view.max())));
    }

    /** Opens the tree to be changed, from anywhere. */
    private static int tree(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation path = id(context, "path");
        if (!Trees.openToChange(player, path, who -> true)) {
            throw PATH_FAILED.create(PathResult.NOT_IN);
        }
        return tell(context, 1, () -> Component.translatable("commands.japi.tree", player.getDisplayName(), pathName(path)));
    }

    /** Plays an effect where the command is. The server does not know which effects exist. */
    private static int effect(CommandContext<CommandSourceStack> context, int ticks) {
        ResourceLocation effect = id(context, "effect");
        Effects.play(context.getSource().getLevel(), effect, context.getSource().getPosition(), ticks);
        return tell(context, 1, () -> Component.translatable("commands.japi.effect", effect.toString()));
    }

    private static int ready(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        int cleared = Cooldowns.clearAll(player);
        return tell(context, cleared, () -> Component.translatable("commands.japi.ready", player.getDisplayName(), cleared));
    }

    private static int enter(CommandContext<CommandSourceStack> context, List<ResourceLocation> order) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation path = id(context, "path");
        check(Progression.enter(player, path, order));
        return tell(context, 1, () -> Component.translatable("commands.japi.entered", player.getDisplayName(), pathName(path)));
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation path = id(context, "path");
        check(Progression.leave(player, path));
        return tell(context, 1, () -> Component.translatable("commands.japi.left", player.getDisplayName(), pathName(path)));
    }

    private static int reorder(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation path = id(context, "path");
        check(Progression.reorder(player, path, order(context)));
        return tell(context, 1, () -> Component.translatable("commands.japi.reordered", player.getDisplayName(), pathName(path)));
    }

    private static int level(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation mastery = id(context, "mastery");
        if (!Progression.setLevel(player, mastery, IntegerArgumentType.getInteger(context, "level"))) {
            throw NOT_IN_PATH.create();
        }
        MasteryView view = Progression.mastery(player, mastery).orElseThrow();
        return tell(context, 1, () -> Component.translatable("commands.japi.level", player.getDisplayName(),
                masteryName(mastery), view.storedLevel(), view.activeLevel()));
    }

    private static int experience(CommandContext<CommandSourceStack> context, ResourceLocation source) throws CommandSyntaxException {
        ServerPlayer player = target(context);
        ResourceLocation mastery = id(context, "mastery");
        ExperienceResult result = Progression.giveExperience(player, mastery, source, DoubleArgumentType.getDouble(context, "amount"));
        if (result.reason() == ExperienceResult.Reason.NOT_IN_PATH) {
            throw NOT_IN_PATH.create();
        }
        String reason = result.reason().name().toLowerCase(Locale.ROOT);
        return tell(context, (int) result.given(), () -> Component.translatable("commands.japi.xp." + reason,
                player.getDisplayName(), masteryName(mastery), number(result.given()), result.newLevel()));
    }

    // Pieces of the command

    private static RequiredArgumentBuilder<CommandSourceStack, ?> player() {
        return Commands.argument("player", EntityArgument.player());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ?> id(
            String name, SuggestionProvider<CommandSourceStack> suggestions) {
        return Commands.argument(name, ResourceLocationArgument.id()).suggests(suggestions);
    }

    private static ServerPlayer target(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return EntityArgument.getPlayer(context, "player");
    }

    private static ResourceLocation id(CommandContext<CommandSourceStack> context, String name) {
        return ResourceLocationArgument.getId(context, name);
    }

    private static List<ResourceLocation> order(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        List<ResourceLocation> order = new ArrayList<>();
        for (String text : StringArgumentType.getString(context, "order").trim().split("[ ,]+")) {
            ResourceLocation id = ResourceLocation.tryParse(text);
            if (id == null) {
                throw BAD_ID.create(text);
            }
            order.add(id);
        }
        return order;
    }

    private static void check(PathResult result) throws CommandSyntaxException {
        if (!result.done()) {
            throw PATH_FAILED.create(result);
        }
    }

    private static Component pathName(ResourceLocation id) {
        return DefinitionLoader.current().path(id).map(PathDefinition::name).orElseGet(() -> Component.literal(id.toString()));
    }

    private static Component masteryName(ResourceLocation id) {
        return DefinitionLoader.current().mastery(id).map(MasteryDefinition::name).orElseGet(() -> Component.literal(id.toString()));
    }

    private static Component reserveName(ResourceLocation id) {
        return DefinitionLoader.current().reserve(id).map(ReserveDefinition::name).orElseGet(() -> Component.literal(id.toString()));
    }

    private static String number(double number) {
        return String.format(Locale.ROOT, "%.1f", number);
    }

    private static int tell(CommandContext<CommandSourceStack> context, int result, Supplier<Component> message) {
        context.getSource().sendSuccess(message, result > 0);
        return result;
    }
}
