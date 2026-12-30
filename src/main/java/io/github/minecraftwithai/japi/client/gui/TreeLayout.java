package io.github.minecraftwithai.japi.client.gui;

import io.github.minecraftwithai.japi.data.NodeDefinition;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Where each node of a tree goes. One that the screen file places is there. The others are worked out: each one a
 * column to the right of all it asks for, and beside its own branch.
 */
final class TreeLayout {
    /** The top left corner of a node, from the one of the tree. */
    record Spot(int x, int y) {
    }

    private final Map<ResourceLocation, NodeDefinition> free = new LinkedHashMap<>();
    private final Map<ResourceLocation, Spot> written;
    private final int across;
    private final Map<ResourceLocation, Integer> lefts = new HashMap<>();
    private final Map<ResourceLocation, Double> rows = new HashMap<>();
    private int nextRow;

    private TreeLayout(Map<ResourceLocation, Spot> written, int across) {
        this.written = written;
        this.across = across;
    }

    /**
     * @param nodes   those that are seen, from the lowest level
     * @param written those that the file places
     * @param across  from a column to the next one
     * @param down    from a row to the next one
     */
    static Map<ResourceLocation, Spot> of(List<NodeDefinition> nodes, Map<ResourceLocation, Spot> written, int across, int down) {
        TreeLayout layout = new TreeLayout(written, across);
        nodes.stream().filter(node -> !written.containsKey(node.id())).forEach(node -> layout.free.put(node.id(), node));
        layout.free.values().stream().filter(node -> layout.parent(node) == null).forEach(layout::placeRow);
        // Under all that the file places.
        int top = written.values().stream().mapToInt(spot -> spot.y() + down).max().orElse(0);
        Map<ResourceLocation, Spot> spots = new HashMap<>(written);
        layout.free.keySet().forEach(id -> spots.put(id,
                new Spot(layout.left(id), top + (int) Math.round(layout.rows.get(id) * down))));
        return spots;
    }

    /** A step to the right of all it asks for, be it placed by the file or not. */
    private int left(ResourceLocation id) {
        if (written.containsKey(id)) {
            return written.get(id).x();
        }
        Integer known = lefts.get(id);
        if (known == null) {
            known = free.get(id).before().stream().filter(before -> free.containsKey(before) || written.containsKey(before))
                    .mapToInt(before -> left(before) + across).max().orElse(0);
            lefts.put(id, known);
        }
        return known;
    }

    /** The one it hangs from: of all it asks for, the farthest to the right. Null for the beginning of a branch. */
    private ResourceLocation parent(NodeDefinition node) {
        return node.before().stream().filter(free::containsKey)
                .max(Comparator.comparingInt(this::left).thenComparing(Comparator.reverseOrder())).orElse(null);
    }

    /** A node with nothing after it takes the next row; the others go in the middle of what hangs from them. */
    private double placeRow(NodeDefinition node) {
        double[] after = free.values().stream().filter(other -> node.id().equals(parent(other))).mapToDouble(this::placeRow).toArray();
        double row = after.length == 0 ? nextRow++ : (after[0] + after[after.length - 1]) / 2;
        rows.put(node.id(), row);
        return row;
    }
}
