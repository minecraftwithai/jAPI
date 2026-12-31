package io.github.minecraftwithai.japi.client.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.client.ClientFiles;
import io.github.minecraftwithai.japi.data.EffectMotion;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * The effects of every mod: the motion, and the images of {@code particles/<name>.json}. The game puts every image of
 * {@code textures/particle} in its sheet, so the mod needs to register nothing.
 */
public final class EffectFiles extends SimplePreparableReloadListener<EffectFiles.Loaded> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static Loaded loaded = new Loaded(Map.of(), Map.of());
    /** Those already in the log, so that a power used each second does not fill it. */
    private static final Set<ResourceLocation> UNKNOWN = new HashSet<>();

    record Loaded(Map<ResourceLocation, EffectMotion> motions, Map<ResourceLocation, List<ResourceLocation>> images) {
    }

    record Effect(EffectMotion motion, List<TextureAtlasSprite> images) {
    }

    // The game marks its own constant this way, and has no other name for the sheet.
    @SuppressWarnings("deprecation")
    static Optional<Effect> get(ResourceLocation id) {
        EffectMotion motion = loaded.motions().get(id);
        List<ResourceLocation> images = loaded.images().getOrDefault(id, List.of());
        if (motion == null || images.isEmpty()) {
            if (UNKNOWN.add(id)) {
                LOGGER.error("The effect {} does not exist, or a file of it has a problem: it needs particle_motion/{}.json and particles/{}.json",
                        id, id.getPath(), id.getPath());
            }
            return Optional.empty();
        }
        TextureAtlas sheet = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        return Optional.of(new Effect(motion, images.stream().map(sheet::getSprite).toList()));
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, EffectMotion> motions = ClientFiles.read(manager, "particle_motion", (id, json) -> EffectMotion.read(json));
        Map<ResourceLocation, List<ResourceLocation>> images = new HashMap<>();
        for (ResourceLocation id : motions.keySet()) {
            ResourceLocation list = id.withPath(name -> "particles/" + name + ".json");
            manager.getResource(list).ifPresent(file -> ClientFiles.readOne(list, id, file, (same, json) -> images(json))
                    .ifPresent(found -> images.put(id, found)));
        }
        return new Loaded(motions, images);
    }

    private static List<ResourceLocation> images(JsonElement json) {
        List<ResourceLocation> images = new ArrayList<>();
        if (json.isJsonObject() && json.getAsJsonObject().get("textures") instanceof JsonArray textures) {
            textures.forEach(texture -> images.add(ResourceLocation.parse(texture.getAsString())));
        }
        return images;
    }

    @Override
    protected void apply(Loaded read, ResourceManager manager, ProfilerFiller profiler) {
        loaded = read;
        UNKNOWN.clear();
        LOGGER.info("Loaded {} particle effects", read.motions().size());
    }
}
