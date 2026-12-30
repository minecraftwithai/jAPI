package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.api.event.NodeEvent;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.ItemList;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import io.github.minecraftwithai.japi.progress.Clock;
import io.github.minecraftwithai.japi.progress.PlayerData;
import io.github.minecraftwithai.japi.progress.PlayerNodes;
import io.github.minecraftwithai.japi.progress.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

/**
 * The nodes of the trees: discovering, learning, preparing and collecting them. Learning is forever; preparing holds
 * points of the level, and only what is prepared works.
 *
 * <p>The place where it may be done, such as an altar, is of the mod.
 */
public final class Nodes {
    /**
     * @param total what there is; {@link Integer#MAX_VALUE} when there is no limit
     * @param used  what the prepared nodes hold
     */
    public record Budget(int total, int used) {
        public int left() {
            return Math.max(0, total - used);
        }
    }

    private Nodes() {
    }

    // Reading

    public static Optional<NodeView> get(Player player, ResourceLocation node) {
        return Side.read(player, (data, definitions) -> definitions.node(node).map(found -> data.nodes().view(definitions, found)))
                .flatMap(view -> view);
    }

    /** The tree of a mastery, from the lowest level, without the nodes that are hidden. */
    public static List<NodeView> tree(Player player, ResourceLocation mastery) {
        return Side.read(player, (data, definitions) -> definitions.nodesOf(mastery).stream()
                .map(node -> data.nodes().view(definitions, node))
                .filter(view -> view.state() != NodeView.State.HIDDEN).toList()).orElse(List.of());
    }

    /** Whether the node counts now. It is the question a mod asks for a passive or an upgrade. */
    public static boolean works(Player player, ResourceLocation node) {
        return get(player, node).map(NodeView::works).orElse(false);
    }

    /** What a number of the power is multiplied by: 1, or less if the node was learned with the lesser catalyst. */
    public static double weakness(Player player, ResourceLocation node, Stat stat) {
        return Side.read(player, (data, definitions) -> definitions.node(node).filter(found -> data.nodes().isWeak(node))
                .flatMap(NodeDefinition::weak).map(weak -> weak.numbers().getOrDefault(stat, 1.0)).orElse(1.0)).orElse(1.0);
    }

    /** The points of the active level of a mastery. */
    public static Budget points(Player player, ResourceLocation mastery) {
        return Side.read(player, (data, definitions) -> new Budget(data.nodes().points(definitions, mastery),
                data.nodes().usedPoints(definitions, mastery))).orElse(new Budget(0, 0));
    }

    /** The places in the bar of a path. */
    public static Budget slots(Player player, ResourceLocation path) {
        return Side.read(player, (data, definitions) -> definitions.path(path).map(found ->
                new Budget(found.slots().orElse(Integer.MAX_VALUE), data.nodes().usedSlots(definitions, found))))
                .flatMap(budget -> budget).orElse(new Budget(0, 0));
    }

    /** What the player lacks to learn a node, to be shown in its text. Empty for one that can be learned now. */
    public static List<Component> missing(Player player, ResourceLocation id) {
        return Side.read(player, (data, definitions) -> definitions.node(id)
                .map(node -> missing(player, data.nodes(), definitions, node))).flatMap(list -> list).orElse(List.of());
    }

    private static List<Component> missing(Player player, PlayerNodes nodes, Definitions definitions, NodeDefinition node) {
        NodeResult result = nodes.canLearn(definitions, node);
        List<Component> missing = new ArrayList<>();
        if (result == NodeResult.ALREADY || result == NodeResult.NOT_IN_PATH || result == NodeResult.NOT_DISCOVERED) {
            return List.of(result.message());
        }
        boolean weak = nodes.isWeak(node.id());
        if (!weak && Progression.activeLevel(player, node.mastery()) < node.level()) {
            missing.add(Component.translatable("japi.missing.level", node.level()));
        }
        if (!weak) {
            missing.addAll(missingNodes(nodes, definitions, node));
        }
        if (payment(player, nodes, node).isEmpty()) {
            ItemList way = node.catalyst().orElseThrow().ways().get(0);
            missing.add(Component.translatable("japi.missing.catalyst", way.missing(player).orElseThrow().describe()));
        }
        return missing;
    }

    /** Only the part of {@link #missing} that speaks of the nodes before it. */
    public static List<Component> missingNodes(Player player, ResourceLocation id) {
        return Side.read(player, (data, definitions) -> definitions.node(id)
                .map(node -> missingNodes(data.nodes(), definitions, node))).flatMap(list -> list).orElse(List.of());
    }

    private static List<Component> missingNodes(PlayerNodes nodes, Definitions definitions, NodeDefinition node) {
        return node.before().stream().filter(before -> !nodes.isLearned(before)).sorted().<Component>map(before -> {
            NodeDefinition other = definitions.node(before).orElseThrow();
            return nodes.isDiscovered(other) ? Component.translatable("japi.missing.node", other.name())
                    : Component.translatable("japi.missing.unknown_node");
        }).toList();
    }

    /** Whether it can be prepared now, or why not. */
    public static NodeResult canPrepare(Player player, ResourceLocation id) {
        return Side.read(player, (data, definitions) -> definitions.node(id).map(node -> data.nodes().canPrepare(definitions, node)))
                .flatMap(result -> result).orElse(NodeResult.UNKNOWN_NODE);
    }

    // Changing

    /** Shows what a node is, for one that asks for it. @return false if there was nothing to discover */
    public static boolean discover(ServerPlayer player, ResourceLocation id) {
        NodeDefinition node = definitions().node(id).orElse(null);
        if (node == null || !nodes(player).discover(node)) {
            return false;
        }
        MinecraftForge.EVENT_BUS.post(new NodeEvent.Discovered(player, id));
        return true;
    }

    /**
     * Learns a node and takes the catalyst: the whole one if the player has it, or else the lesser one. Learning a
     * weak node again, with the whole catalyst, makes it whole. Nobody pays in creative mode.
     */
    public static NodeResult learn(ServerPlayer player, ResourceLocation id) {
        NodeDefinition node = definitions().node(id).orElse(null);
        if (node == null) {
            return NodeResult.UNKNOWN_NODE;
        }
        NodeResult result = canLearn(player, node);
        if (!result.done()) {
            return result;
        }
        if (MinecraftForge.EVENT_BUS.post(new NodeEvent.Learning(player, id))) {
            return NodeResult.CANCELED;
        }
        // Asked again: who heard the event may have changed the player.
        result = canLearn(player, node);
        if (result.done()) {
            Payment payment = payment(player, nodes(player), node).orElseThrow();
            payment.items().ifPresent(items -> items.take(player));
            learned(player, id, payment.weak());
        }
        return result;
    }

    private static NodeResult canLearn(ServerPlayer player, NodeDefinition node) {
        NodeResult result = nodes(player).canLearn(definitions(), node);
        return result.done() && payment(player, nodes(player), node).isEmpty() ? NodeResult.MISSING_CATALYST : result;
    }

    /** Teaches a node whatever the level, the nodes before it and the catalyst: a gift, or a command. */
    public static boolean give(ServerPlayer player, ResourceLocation id) {
        PlayerNodes nodes = nodes(player);
        if (definitions().node(id).isEmpty() || nodes.isLearned(id) && !nodes.isWeak(id)) {
            return false;
        }
        learned(player, id, false);
        return true;
    }

    private static void learned(ServerPlayer player, ResourceLocation id, boolean weak) {
        nodes(player).learn(id, weak);
        MinecraftForge.EVENT_BUS.post(new NodeEvent.Learned(player, id, weak));
    }

    /** Puts points of the level in a node that was learned. */
    public static NodeResult prepare(ServerPlayer player, ResourceLocation id) {
        NodeDefinition node = definitions().node(id).orElse(null);
        if (node == null) {
            return NodeResult.UNKNOWN_NODE;
        }
        NodeResult result = nodes(player).prepare(definitions(), node);
        if (result.done()) {
            PlayerData.require(player).bars().settle(definitions(), definitions().pathOf(node.mastery()).orElseThrow());
            MinecraftForge.EVENT_BUS.post(new NodeEvent.Prepared(player, id));
        }
        return result;
    }

    /** Takes the points back, as many times in a day as the path allows. The upgrades of the node go with it. */
    public static NodeResult collect(ServerPlayer player, ResourceLocation id) {
        NodeDefinition node = definitions().node(id).orElse(null);
        if (node == null) {
            return NodeResult.UNKNOWN_NODE;
        }
        long day = Clock.of(player.server).day();
        NodeResult result = nodes(player).canCollect(definitions(), node, day);
        if (result.done()) {
            collected(player, nodes(player).collect(definitions(), node, day), false);
        }
        return result;
    }

    /** How many nodes the player may still collect today; {@link Integer#MAX_VALUE} when there is no limit. */
    public static int collectsLeft(ServerPlayer player, ResourceLocation path) {
        PathDefinition found = definitions().path(path).orElse(null);
        return found == null ? 0 : nodes(player).collectsLeft(found, Clock.of(player.server).day());
    }

    /** As if the player had never learned it. The catalyst does not come back. */
    public static boolean forget(ServerPlayer player, ResourceLocation id) {
        NodeDefinition node = definitions().node(id).orElse(null);
        if (node == null || !nodes(player).isLearned(id)) {
            return false;
        }
        collected(player, nodes(player).forget(definitions(), node), true);
        return true;
    }

    /**
     * Collects what no longer fits in the points and in the bar, the highest first. jAPI calls it when a level, a
     * position or a file changes.
     */
    public static void fit(ServerPlayer player) {
        collected(player, nodes(player).fit(definitions()), true);
    }

    private static void collected(ServerPlayer player, List<ResourceLocation> nodes, boolean forced) {
        nodes.forEach(node -> MinecraftForge.EVENT_BUS.post(new NodeEvent.Collected(player, node, forced)));
    }

    /** @param items empty when it is free */
    private record Payment(Optional<ItemList> items, boolean weak) {
    }

    private static Optional<Payment> payment(Player player, PlayerNodes nodes, NodeDefinition node) {
        if (node.catalyst().isEmpty() || player.getAbilities().instabuild) {
            return Optional.of(new Payment(Optional.empty(), false));
        }
        Optional<Payment> whole = node.catalyst().get().affordable(player).map(items -> new Payment(Optional.of(items), false));
        return whole.isPresent() || nodes.isWeak(node.id()) ? whole
                : node.weak().flatMap(weak -> weak.catalyst().affordable(player)).map(items -> new Payment(Optional.of(items), true));
    }

    private static Definitions definitions() {
        return DefinitionLoader.current();
    }

    private static PlayerNodes nodes(ServerPlayer player) {
        return PlayerData.require(player).nodes();
    }
}
