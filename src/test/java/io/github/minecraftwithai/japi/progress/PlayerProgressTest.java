package io.github.minecraftwithai.japi.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.api.ExperienceResult;
import io.github.minecraftwithai.japi.api.ExperienceResult.Reason;
import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.PathResult;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.Definitions.Kind;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PlayerProgressTest {
    private static final ResourceLocation WIZARD = id("wizard");
    private static final ResourceLocation SMITH = id("smith");
    private static final ResourceLocation HERMIT = id("hermit");
    private static final ResourceLocation MAGIC = id("magic");
    private static final ResourceLocation POTIONS = id("potions");
    private static final ResourceLocation SHAPES = id("shapes");
    private static final ResourceLocation FORGE = id("forge");
    private static final ResourceLocation CAST = id("cast");
    private static final ResourceLocation OTHER = id("other");
    private static final Clock START = new Clock(1000, 0);

    private static final Map<ResourceLocation, JsonElement> PATHS = Map.of(
            WIZARD, json("{'masteries': ['t:magic', 't:potions', 't:shapes']}"),
            SMITH, json("{'masteries': ['t:forge']}"),
            HERMIT, json("{'masteries': ['t:peace'], 'exclusive': true}"));
    private static final String CAPS = "{'caps': [20, 14, 7], 'curve': [100]}";
    private static final Map<ResourceLocation, JsonElement> MASTERIES = Map.of(
            MAGIC, json("{'caps': [20, 14, 7], 'curve': [100], 'sources': {'t:cast': {'amount': 10, 'per_day': 50,"
                    + " 'repeat': {'drop': 0.25, 'minimum': 0.5, 'recover': 100}}}}"),
            POTIONS, json(CAPS), SHAPES, json(CAPS),
            FORGE, json("{'cap': 3, 'start_level': 0, 'curve': [10, 20]}"),
            id("peace"), json("{'cap': 3, 'curve': [10]}"));
    private static final Definitions DATA = Definitions.read(Map.of(Kind.PATH, PATHS, Kind.MASTERY, MASTERIES),
            (file, problem) -> { throw new AssertionError(file + ": " + problem); });

    private final PlayerProgress player = new PlayerProgress();

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("t", name);
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    private MasteryView view(ResourceLocation mastery) {
        return player.mastery(DATA, mastery).orElseThrow();
    }

    private double cast(long ticks, long day) {
        return player.give(DATA, MAGIC, CAST, 10, new Clock(ticks, day)).given();
    }

    @Test
    void enteringStartsEveryMastery() {
        assertEquals(0, view(MAGIC).activeLevel());
        assertEquals(PathResult.DONE, player.enter(DATA, WIZARD, List.of()));
        assertEquals(new MasteryView(MAGIC, 0, 1, 1, 20, 0, 100), view(MAGIC));
        assertEquals(new MasteryView(SHAPES, 2, 1, 1, 7, 0, 100), view(SHAPES));
        assertEquals(PathResult.ALREADY_IN, player.enter(DATA, WIZARD, List.of()));
        assertEquals(PathResult.UNKNOWN_PATH, player.enter(DATA, id("nothing"), List.of()));
    }

    @Test
    void theOrderMustHaveEachMasteryOnce() {
        assertEquals(PathResult.WRONG_ORDER, player.enter(DATA, WIZARD, List.of(MAGIC, POTIONS)));
        assertEquals(PathResult.WRONG_ORDER, player.enter(DATA, WIZARD, List.of(MAGIC, MAGIC, POTIONS)));
        assertEquals(PathResult.WRONG_ORDER, player.enter(DATA, WIZARD, List.of(MAGIC, POTIONS, FORGE)));
        assertEquals(PathResult.NOT_IN, player.reorder(DATA, WIZARD, List.of(SHAPES, MAGIC, POTIONS)));
        assertEquals(PathResult.DONE, player.enter(DATA, WIZARD, List.of(SHAPES, MAGIC, POTIONS)));
        assertEquals(20, view(SHAPES).cap());
        assertEquals(7, view(POTIONS).cap());
    }

    @Test
    void pathsLiveTogetherUnlessOneIsExclusive() {
        player.enter(DATA, WIZARD, List.of());
        assertEquals(PathResult.DONE, player.enter(DATA, SMITH, List.of()));
        assertEquals(PathResult.CONFLICT, player.enter(DATA, HERMIT, List.of()));
        player.leave(DATA, WIZARD);
        player.leave(DATA, SMITH);
        assertEquals(PathResult.DONE, player.enter(DATA, HERMIT, List.of()));
        assertEquals(PathResult.CONFLICT, player.enter(DATA, SMITH, List.of()));
    }

    @Test
    void leavingPutsThePathToSleepAndLosesNothing() {
        List<ResourceLocation> order = List.of(POTIONS, SHAPES, MAGIC);
        player.enter(DATA, WIZARD, order);
        player.setLevel(DATA, POTIONS, 9);
        assertEquals(PathResult.DONE, player.leave(DATA, WIZARD));
        assertEquals(PathResult.NOT_IN, player.leave(DATA, WIZARD));
        assertEquals(0, view(POTIONS).activeLevel());
        assertEquals(9, view(POTIONS).storedLevel());
        assertEquals(Reason.NOT_IN_PATH, player.give(DATA, POTIONS, OTHER, 50, START).reason());
        assertTrue(player.setLevel(DATA, POTIONS, 3).isEmpty());
        player.enter(DATA, WIZARD, List.of());
        assertEquals(9, view(POTIONS).activeLevel());
        assertEquals(order, player.order(DATA.path(WIZARD).orElseThrow()));
    }

    @Test
    void aLowerPositionHoldsTheLevelAndGivesItBack() {
        player.enter(DATA, WIZARD, List.of());
        player.setLevel(DATA, MAGIC, 18);
        player.reorder(DATA, WIZARD, List.of(POTIONS, SHAPES, MAGIC));
        assertEquals(new MasteryView(MAGIC, 2, 18, 7, 7, 0, 0), view(MAGIC));
        assertEquals(Reason.AT_CAP, player.give(DATA, MAGIC, OTHER, 1000, START).reason());
        player.reorder(DATA, WIZARD, List.of(MAGIC, POTIONS, SHAPES));
        assertEquals(18, view(MAGIC).activeLevel());
    }

    @Test
    void experienceMayPassManyLevelsAndStopsAtTheCap() {
        player.enter(DATA, SMITH, List.of());
        ExperienceResult first = player.give(DATA, FORGE, OTHER, 25, START);
        assertEquals(new ExperienceResult(Reason.GIVEN, 25, 0, 2), first);
        assertEquals(new MasteryView(FORGE, 0, 2, 2, 3, 5, 20), view(FORGE));
        assertEquals(3, player.give(DATA, FORGE, OTHER, 500, START).newLevel());
        assertEquals(new MasteryView(FORGE, 0, 3, 3, 3, 0, 0), view(FORGE));
        assertEquals(Reason.AT_CAP, player.give(DATA, FORGE, OTHER, 1, START).reason());
    }

    @Test
    void smallFractionsStillReachTheLevel() {
        player.enter(DATA, SMITH, List.of());
        for (int i = 0; i < 100; i++) {
            player.give(DATA, FORGE, OTHER, 0.1, START);
        }
        assertEquals(1, view(FORGE).storedLevel());
        assertEquals(0, view(FORGE).experience(), 1e-6);
    }

    @Test
    void repeatingIsWorthLessAndRestingBringsItBack() {
        player.enter(DATA, WIZARD, List.of());
        assertEquals(10, cast(1000, 0));
        assertEquals(7.5, cast(1000, 0));
        assertEquals(5, cast(1000, 0));
        assertEquals(5, cast(1000, 0), "never under the minimum");
        assertEquals(10, player.give(DATA, MAGIC, OTHER, 10, START).given(), "another source is not tired");
        assertEquals(7.5, cast(1050, 0), "half of the rest gives half of it back");
        assertEquals(10, cast(1150, 0), "all of it");
        assertTrue(cast(10, 0) > 0, "a clock that went back does not break it");
    }

    @Test
    void aSourceStopsAtTheLimitOfTheDay() {
        player.enter(DATA, WIZARD, List.of());
        double given = 0;
        for (int i = 0; i < 20; i++) {
            given += cast(1000 + i * 1000L, 0);
        }
        assertEquals(50, given);
        assertEquals(Reason.DAY_LIMIT, player.give(DATA, MAGIC, CAST, 10, new Clock(50_000, 0)).reason());
        assertEquals(10, cast(50_000, 1), "another day");
    }

    @Test
    void refusesExperienceThatIsNotANumber() {
        player.enter(DATA, WIZARD, List.of());
        for (double wrong : new double[] {-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> player.give(DATA, MAGIC, OTHER, wrong, START));
        }
        assertEquals(Reason.WORTH_NOTHING, player.give(DATA, MAGIC, OTHER, 0, START).reason());
    }

    @Test
    void savingAndLoadingKeepsEverything() {
        player.enter(DATA, WIZARD, List.of(SHAPES, MAGIC, POTIONS));
        player.enter(DATA, SMITH, List.of());
        player.leave(DATA, SMITH);
        cast(1000, 0);
        cast(1000, 0);
        CompoundTag saved = player.save();
        PlayerProgress loaded = new PlayerProgress();
        loaded.load(saved);
        assertEquals(saved, loaded.save());
        assertEquals(player.mastery(DATA, MAGIC), loaded.mastery(DATA, MAGIC));
        assertEquals(player.order(DATA.path(WIZARD).orElseThrow()), loaded.order(DATA.path(WIZARD).orElseThrow()));
        assertFalse(loaded.isIn(DATA, SMITH));
        assertEquals(5, loaded.give(DATA, MAGIC, CAST, 10, START).given(), "leaving the game does not rest a source");
        assertFalse(player.saveForClient().toString().contains("tiredness"));
    }

    @Test
    void whatHasNoFileSleepsAndComesBack() {
        player.enter(DATA, WIZARD, List.of());
        player.setLevel(DATA, MAGIC, 12);
        assertFalse(player.isIn(Definitions.EMPTY, WIZARD));
        assertTrue(player.mastery(Definitions.EMPTY, MAGIC).isEmpty());
        PlayerProgress loaded = new PlayerProgress();
        loaded.load(player.save());
        assertEquals(12, loaded.mastery(DATA, MAGIC).orElseThrow().activeLevel());
    }

    @Test
    void aMasteryAddedByTheModStartsForWhoIsAlreadyIn() {
        Definitions old = Definitions.read(Map.of(Kind.PATH, Map.of(WIZARD, json("{'masteries': ['t:potions', 't:magic']}")),
                Kind.MASTERY, MASTERIES), (file, problem) -> { });
        player.enter(old, WIZARD, List.of(MAGIC, POTIONS));
        assertEquals(List.of(MAGIC, POTIONS, SHAPES), player.order(DATA.path(WIZARD).orElseThrow()));
        assertEquals(1, view(SHAPES).activeLevel());
        assertEquals(2, player.give(DATA, SHAPES, OTHER, 100, START).newLevel());
    }

    @Test
    void damagedDataIsLeftOut() {
        CompoundTag tag = new CompoundTag();
        CompoundTag paths = new CompoundTag();
        paths.put("Not An Id", new CompoundTag());
        tag.put("paths", paths);
        tag.putString("masteries", "text");
        player.load(tag);
        assertTrue(player.activePaths(DATA).isEmpty());
    }

    @Test
    void tellsOnceThatItChanged() {
        assertFalse(player.takeChanged());
        player.enter(DATA, WIZARD, List.of());
        assertTrue(player.takeChanged());
        assertFalse(player.takeChanged());
        player.enter(DATA, WIZARD, List.of());
        assertFalse(player.takeChanged(), "nothing changed");
    }
}
