package io.github.minecraftwithai.japi.testmod;

import static io.github.minecraftwithai.japi.testmod.TestMod.*;
import static io.github.minecraftwithai.japi.testmod.TestPlayers.equal;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The biomes of a mod in the land of the game. */
@GameTestHolder(ID)
@PrefixGameTestTemplate(false)
public final class BiomeGameTests {
    private static final ResourceKey<Biome> HILLS = ResourceKey.create(Registries.BIOME, id("glass_hills"));

    private BiomeGameTests() {
    }

    private static Holder<MultiNoiseBiomeSourceParameterList> overworld(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
    }

    /** Against the list that the game makes by itself. */
    @GameTest(template = "empty")
    public static void onlyItsPartOfTheLandChanges(GameTestHelper helper) {
        Climate.ParameterList<ResourceKey<Biome>> old = MultiNoiseBiomeSourceParameterList.knownPresets().get(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD);
        Climate.ParameterList<Holder<Biome>> now = overworld(helper).value().parameters();
        RandomSource random = RandomSource.create(3);
        int taken = 0;
        for (int i = 0; i < 20_000; i++) {
            Climate.TargetPoint point = Climate.target(random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, 0,
                    random.nextFloat() * 2 - 1);
            ResourceKey<Biome> before = old.findValue(point);
            boolean part = before == Biomes.PLAINS && point.humidity() <= -2000 && point.weirdness() <= 0;
            equal(helper, part ? HILLS : before, now.findValue(point).unwrapKey().orElseThrow(), point.toString());
            taken += part ? 1 : 0;
        }
        helper.assertTrue(taken > 100, "points of the plains: " + taken);
        helper.succeed();
    }

    /** A world with a name that opens without the mod, and not with every land written in it. */
    @GameTest(template = "empty")
    public static void theWorldKeepsOnlyTheName(GameTestHelper helper) {
        RegistryAccess registries = helper.getLevel().registryAccess();
        BiomeSource source = MultiNoiseBiomeSource.createFromPreset(overworld(helper));
        equal(helper, true, source.possibleBiomes().stream().anyMatch(biome -> biome.is(HILLS)), "the world knows it");
        JsonElement saved = BiomeSource.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), source).result().orElseThrow();
        equal(helper, JsonParser.parseString("{'type': 'minecraft:multi_noise', 'preset': 'minecraft:overworld'}"), saved, "what is saved");
        helper.succeed();
    }
}
