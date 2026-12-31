package io.github.minecraftwithai.japi.api.client;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.Event;

/**
 * Before a screen made from a file is drawn, on the Forge bus of the client. jAPI already filled the elements it knows;
 * a mod fills its own, or changes those.
 */
public final class FillScreenEvent extends Event {
    private final ResourceLocation screen;
    private final ResourceLocation about;
    private final Map<String, Look> looks;

    public FillScreenEvent(ResourceLocation screen, ResourceLocation about, Map<String, Look> looks) {
        this.screen = screen;
        this.about = about;
        this.looks = looks;
    }

    /** The name of the file, such as {@code mod:bar}. */
    public ResourceLocation screen() {
        return screen;
    }

    /** What it shows: the path of a bar, the mastery of a tree, the node of the text of a node. */
    public ResourceLocation about() {
        return about;
    }

    /** How the element with this name will look, to be changed. */
    public Look look(String element) {
        return looks.computeIfAbsent(element, name -> new Look());
    }
}
