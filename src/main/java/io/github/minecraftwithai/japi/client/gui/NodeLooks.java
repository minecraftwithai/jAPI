package io.github.minecraftwithai.japi.client.gui;

import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.client.ClientData;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiSheet;
import io.github.minecraftwithai.japi.data.Icon;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import java.util.Optional;

/** How a node is shown, in the tree and in its text. */
final class NodeLooks {
    private NodeLooks() {
    }

    /** The state of the pieces for a state of the node. */
    static String piece(NodeView.State state) {
        return switch (state) {
            case OPEN -> "open";
            case LEARNED -> "learned";
            case PREPARED -> "prepared";
            case SEALED, HIDDEN -> GuiSheet.NORMAL;
        };
    }

    /** Of the line that comes to it. */
    static int color(NodeView.State state) {
        return switch (state) {
            case OPEN -> 0xffffd45e;
            case LEARNED -> 0xffffffff;
            case PREPARED -> 0xffa5e06a;
            case SEALED, HIDDEN -> 0xff85868e;
        };
    }

    /** Its own icon, the one of its power, or the one the screen file has for it. */
    static Icon icon(NodeDefinition node, NodeView view, GuiScreen screen) {
        if (!view.discovered()) {
            return PowerBar.UNKNOWN;
        }
        return node.icon().or(() -> node.power().flatMap(ClientData.definitions()::power).flatMap(power -> power.icon()))
                .or(() -> screen.element("icon_" + node.id().getPath()).flatMap(element -> element.sheet().map(sheet ->
                        new Icon(false, sheet.withPath(name -> name + "/" + element.piece()))))).or(() -> Optional.of(PowerBar.UNKNOWN)).get();
    }
}
