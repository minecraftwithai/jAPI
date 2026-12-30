package io.github.minecraftwithai.japi.client.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.data.DataException;
import io.github.minecraftwithai.japi.data.GuiScreen;
import io.github.minecraftwithai.japi.data.GuiScreen.Element;
import io.github.minecraftwithai.japi.data.GuiSheet;
import io.github.minecraftwithai.japi.data.GuiSheet.Piece;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/** The sheets and screens of every mod, read with the textures: F3+T reads them again. */
public final class GuiFiles extends SimplePreparableReloadListener<GuiFiles.Loaded> {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The plain pieces of jAPI, for what a mod does not have. */
    private static final ResourceLocation PLAIN = ResourceLocation.fromNamespaceAndPath(JapiMod.ID, "japi_gui");
    private static Loaded loaded = new Loaded(Map.of(), Map.of());

    record Loaded(Map<ResourceLocation, GuiSheet> sheets, Map<ResourceLocation, GuiScreen> screens) {
    }

    /** A piece and the sheet it is in. */
    public record Found(GuiSheet sheet, Piece piece) {
        public ResourceLocation texture() {
            return sheet.id().withPath(name -> "textures/gui/" + name + ".png");
        }
    }

    @FunctionalInterface
    private interface FileReader<T> {
        T read(ResourceLocation id, JsonElement json) throws DataException;
    }

    public static Optional<GuiScreen> screen(ResourceLocation id) {
        return Optional.ofNullable(loaded.screens().get(id));
    }

    /** The piece, or the plain one of jAPI with the same name, or its question mark. */
    public static Optional<Found> piece(ResourceLocation sheet, String name) {
        return find(loaded, sheet, name).or(() -> plain(name)).or(() -> plain("unknown"));
    }

    static Optional<Found> plain(String name) {
        return find(loaded, PLAIN, name);
    }

    private static Optional<Found> find(Loaded from, ResourceLocation id, String name) {
        GuiSheet sheet = from.sheets().get(id);
        return sheet == null ? Optional.empty() : sheet.piece(name).map(piece -> new Found(sheet, piece));
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return new Loaded(read(manager, "gui_sheets", GuiSheet::read), read(manager, "gui_screens", GuiScreen::read));
    }

    @Override
    protected void apply(Loaded read, ResourceManager manager, ProfilerFiller profiler) {
        loaded = read;
        for (GuiScreen screen : read.screens().values()) {
            for (Element element : screen.elements()) {
                element.sheet().filter(sheet -> find(read, sheet, element.piece()).isEmpty()).ifPresent(sheet ->
                        LOGGER.error("Problem in {}: the element {} uses the piece {}/{}, which does not exist; a plain one is shown",
                                screen.id(), element.id(), sheet, element.piece()));
            }
        }
        LOGGER.info("Loaded {} sheets and {} screens", read.sheets().size(), read.screens().size());
    }

    private static <T> Map<ResourceLocation, T> read(ResourceManager manager, String folder, FileReader<T> reader) {
        FileToIdConverter converter = FileToIdConverter.json(folder);
        Map<ResourceLocation, T> files = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file : converter.listMatchingResources(manager).entrySet()) {
            ResourceLocation id = converter.fileToId(file.getKey());
            try (Reader text = file.getValue().openAsReader()) {
                files.put(id, reader.read(id, JsonParser.parseReader(text)));
            } catch (IOException | JsonParseException | DataException e) {
                LOGGER.error("Problem in {}: {}", file.getKey(), e.getMessage());
            }
        }
        return files;
    }
}
