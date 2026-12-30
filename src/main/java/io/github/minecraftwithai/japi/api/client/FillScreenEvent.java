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
    private final Map<String, Look> looks;

    public FillScreenEvent(ResourceLocation screen, Map<String, Look> looks) {
        this.screen = screen;
        this.looks = looks;
    }

    /** The name of the file, such as {@code mod:bar}. */
    public ResourceLocation screen() {
        return screen;
    }

    /** How the element with this name will look, to be changed. */
    public Look look(String element) {
        return looks.computeIfAbsent(element, name -> new Look());
    }
}
