package io.github.minecraftwithai.japi.world;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.data.BiomePlace;
import io.github.minecraftwithai.japi.data.DataException;
import io.github.minecraftwithai.japi.data.DefinitionLoader;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;

/**
 * Puts the biomes of the mods in the land, as the files in {@code japi/biome} say. It happens once, when a world opens and
 * before any of its land is made.
 *
 * <p>The world itself only keeps the name of the list of biomes of the game, and never what is in it: without the mod,
 * the world opens all the same.
 */
@Mod.EventBusSubscriber(modid = JapiMod.ID)
public final class BiomePlaces {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The field {@code parameters}, by the name it has in the game of the players. */
    private static final String LANDS = "f_273815_";

    private BiomePlaces() {
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onStart(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        // In the order of the names: with two biomes in the same land, each computer must do the same.
        Map<ResourceLocation, JsonElement> files = new TreeMap<>(DefinitionLoader.files(server.getResourceManager(), "japi/biome"));
        int placed = 0;
        for (Map.Entry<ResourceLocation, JsonElement> file : files.entrySet()) {
            try {
                place(BiomePlace.read(file.getValue()), server.registryAccess());
                placed++;
            } catch (DataException e) {
                LOGGER.error("Problem in the biome {}: {}", file.getKey(), e.getMessage());
            }
        }
        if (placed > 0) {
            LOGGER.info("Biomes placed in the land: {}", placed);
        }
    }

    private static void place(BiomePlace place, RegistryAccess registries) throws DataException {
        Registry<Biome> biomes = registries.registryOrThrow(Registries.BIOME);
        Holder<Biome> biome = biome(biomes, place.biome());
        MultiNoiseBiomeSourceParameterList world = registries.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getOptional(place.world())
                .orElseThrow(() -> new DataException("there is no world " + place.world()));
        Climate.ParameterList<Holder<Biome>> before = world.parameters();
        if (before.values().stream().anyMatch(land -> land.getSecond().is(place.biome()))) {
            return;
        }
        Set<Holder<Biome>> givers = new HashSet<>();
        for (ResourceLocation giver : place.inside()) {
            givers.add(biome(biomes, giver));
        }
        Climate.ParameterList<Holder<Biome>> after = SharedLand.of(before, place, givers::contains, biome);
        if (after == before) {
            throw new DataException("no land of " + place.inside() + " in " + place.world() + " has this climate");
        }
        ObfuscationReflectionHelper.setPrivateValue(MultiNoiseBiomeSourceParameterList.class, world, after, LANDS);
    }

    private static Holder<Biome> biome(Registry<Biome> biomes, ResourceLocation id) throws DataException {
        return biomes.getHolder(ResourceKey.create(Registries.BIOME, id)).orElseThrow(() -> new DataException("there is no biome " + id));
    }
}
