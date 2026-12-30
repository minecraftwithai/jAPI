package io.github.minecraftwithai.japi.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.api.NodeResult;
import io.github.minecraftwithai.japi.api.NodeView;
import io.github.minecraftwithai.japi.api.NodeView.State;
import io.github.minecraftwithai.japi.api.PowerTypes;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.Definitions.Kind;
import io.github.minecraftwithai.japi.data.NodeDefinition;
import io.github.minecraftwithai.japi.data.PathDefinition;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class PlayerNodesTest {
    private static final Map<ResourceLocation, JsonElement> NODES = new HashMap<>();
    private static final Definitions DATA;

    static {
        PowerTypes.register(id("none"), use -> { });
        node("fire", "'power': 't:fire', 'level': 4");
        node("water", "'power': 't:water', 'level': 5, 'points': 2, 'requires': ['t:fire']");
        node("lava", "'upgrades': 't:fire', 'level': 8");
        node("aura", "'level': 3, 'points': 3");
        node("text", "'level': 2, 'discovery': 'needed'");
        node("secret", "'level': 2, 'discovery': 'secret'");
        NODES.put(id("brew"), json("{'mastery': 't:potions', 'power': 't:brew'}"));
        DATA = read(NODES, "", (file, problem) -> { throw new AssertionError(file + ": " + problem); });
    }

    private final PlayerData player = new PlayerData();

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("t", name);
    }

    private static JsonElement json(String text) {
        return JsonParser.parseString(text.replace('\'', '"'));
    }

    private static void node(String name, String fields) {
        NODES.put(id(name), json("{'mastery': 't:magic', " + fields + "}"));
    }

    private static Definitions read(Map<ResourceLocation, JsonElement> nodes, String magic, Definitions.Problems problems) {
        return Definitions.read(Map.of(
                Kind.PATH, Map.of(id("wizard"), json("{'masteries': ['t:magic', 't:potions'], 'slots': 2, 'collects_per_day': 1}"),
                        id("smith"), json("{'masteries': ['t:forge']}")),
                Kind.MASTERY, Map.of(id("magic"), json("{'caps': [20, 5], 'curve': [10]" + magic + "}"),
                        id("potions"), json("{'caps': [20, 5], 'curve': [10]}"), id("forge"), json("{'cap': 5, 'curve': [10]}")),
                Kind.POWER, Map.of(id("fire"), json("{'type': 't:none'}"), id("water"), json("{'type': 't:none'}"),
                        id("brew"), json("{'type': 't:none'}"), id("x"), json("{'type': 't:none'}")),
                Kind.NODE, nodes), problems);
    }

    private static NodeDefinition find(String name) {
        return DATA.node(id(name)).orElseThrow();
    }

    private void wizard(int level) {
        player.progress().enter(DATA, id("wizard"), List.of());
        player.progress().setLevel(DATA, id("magic"), level);
    }

    private NodeView view(String name) {
        return player.nodes().view(DATA, find(name));
    }

    private NodeResult learn(String name) {
        NodeResult result = player.nodes().canLearn(DATA, find(name));
        if (result.done()) {
            player.nodes().learn(id(name), false);
        }
        return result;
    }

    private NodeResult prepare(String name) {
        return player.nodes().prepare(DATA, find(name));
    }

    private void ready(String... names) {
        for (String name : names) {
            player.nodes().learn(id(name), false);
            assertEquals(NodeResult.DONE, prepare(name), name);
        }
    }

    @Test
    void aNodeGoesThroughItsStates() {
        assertEquals(NodeResult.NOT_IN_PATH, learn("fire"));
        wizard(3);
        assertEquals(State.SEALED, view("fire").state());
        assertEquals(NodeResult.LOW_LEVEL, learn("fire"));
        wizard(3);
        player.progress().setLevel(DATA, id("magic"), 5);
        assertEquals(State.OPEN, view("fire").state());
        assertEquals(State.SEALED, view("water").state(), "the fire comes before");
        assertEquals(NodeResult.MISSING_NODE, learn("water"));
        assertEquals(NodeResult.NOT_LEARNED, prepare("fire"));
        assertEquals(NodeResult.DONE, learn("fire"));
        assertEquals(State.LEARNED, view("fire").state());
        assertFalse(view("fire").works(), "learning is not preparing");
        assertEquals(NodeResult.DONE, learn("water"), "learned is enough for what comes next");
        assertEquals(NodeResult.DONE, prepare("fire"));
        assertEquals(new NodeView(id("fire"), State.PREPARED, true, true, false, true, true), view("fire"));
        assertEquals(NodeResult.ALREADY, prepare("fire"));
    }

    @Test
    void whatIsNotDiscoveredCannotBeLearned() {
        wizard(5);
        assertEquals(State.HIDDEN, view("secret").state());
        assertEquals(State.SEALED, view("text").state());
        assertFalse(view("text").discovered());
        assertEquals(NodeResult.NOT_DISCOVERED, learn("text"));
        assertTrue(player.nodes().discover(find("secret")));
        assertFalse(player.nodes().discover(find("secret")));
        assertFalse(player.nodes().discover(find("fire")), "everybody sees it");
        assertEquals(State.OPEN, view("secret").state());
    }

    @Test
    void preparedNodesShareThePointsOfTheLevel() {
        wizard(5);
        ready("fire", "aura");
        assertEquals(4, player.nodes().usedPoints(DATA, id("magic")));
        player.nodes().learn(id("water"), false);
        assertEquals(NodeResult.NO_POINTS, prepare("water"));
        assertEquals(5, player.nodes().points(DATA, id("magic")));
        Definitions rich = read(NODES, ", 'points_per_level': 3", (file, problem) -> { });
        assertEquals(15, player.nodes().points(rich, id("magic")));
    }

    @Test
    void theBarOfThePathIsAnotherLimit() {
        wizard(20);
        ready("fire", "brew", "aura");
        player.nodes().learn(id("water"), false);
        assertEquals(NodeResult.NO_SLOT, prepare("water"), "two powers of any mastery; the passive takes no place");
        ready("lava");
        assertEquals(2, player.nodes().usedSlots(DATA, DATA.path(id("wizard")).orElseThrow()));
    }

    @Test
    void anUpgradeWorksWithItsPower() {
        wizard(20);
        assertEquals(NodeResult.MISSING_NODE, learn("lava"));
        learn("fire");
        assertEquals(NodeResult.DONE, learn("lava"));
        assertEquals(NodeResult.BASE_NOT_PREPARED, prepare("lava"));
        prepare("fire");
        assertEquals(NodeResult.DONE, prepare("lava"));
        assertEquals(1, player.nodes().usedPoints(DATA, id("magic")), "an upgrade is free");
        assertTrue(view("lava").works());
        assertEquals(List.of(id("lava"), id("fire")), player.nodes().collect(DATA, find("fire"), 1));
        assertFalse(view("lava").prepared());
        assertTrue(view("lava").learned());
    }

    @Test
    void collectingHasALimitForEachDay() {
        wizard(20);
        ready("fire", "aura");
        assertEquals(NodeResult.NOT_PREPARED, player.nodes().canCollect(DATA, find("water"), 7));
        assertEquals(NodeResult.DONE, player.nodes().canCollect(DATA, find("fire"), 7));
        player.nodes().collect(DATA, find("fire"), 7);
        assertEquals(NodeResult.DAY_LIMIT, player.nodes().canCollect(DATA, find("aura"), 7));
        assertEquals(NodeResult.DONE, player.nodes().canCollect(DATA, find("aura"), 8));
    }

    @Test
    void aLowerLevelSealsAndCollectsOnlyWhatDoesNotFit() {
        wizard(20);
        ready("fire", "aura", "water");
        player.progress().setLevel(DATA, id("magic"), 5);
        assertEquals(List.of(id("water")), player.nodes().fit(DATA), "6 points in 5: the highest goes");
        player.progress().setLevel(DATA, id("magic"), 4);
        assertEquals(List.of(), player.nodes().fit(DATA));
        player.progress().setLevel(DATA, id("magic"), 3);
        assertEquals(List.of(id("fire")), player.nodes().fit(DATA));
        assertTrue(view("aura").works());
    }

    @Test
    void leavingThePathCollectsNothing() {
        wizard(20);
        ready("fire", "lava");
        player.progress().leave(DATA, id("wizard"));
        assertEquals(List.of(), player.nodes().fit(DATA));
        assertFalse(view("fire").works());
        player.progress().enter(DATA, id("wizard"), List.of());
        assertTrue(view("lava").works());
    }

    @Test
    void aNodeThatNoFileHasGivesThePointsBackAndIsKept() {
        wizard(5);
        ready("fire", "aura");
        Map<ResourceLocation, JsonElement> fewer = new HashMap<>(NODES);
        fewer.remove(id("aura"));
        Definitions without = read(fewer, "", (file, problem) -> { });
        assertEquals(1, player.nodes().usedPoints(without, id("magic")));
        PlayerData loaded = new PlayerData();
        loaded.load(player.save());
        assertTrue(loaded.nodes().view(DATA, find("aura")).works());
    }

    @Test
    void savingKeepsEverything() {
        wizard(20);
        ready("fire");
        player.nodes().learn(id("water"), true);
        player.nodes().discover(find("secret"));
        player.nodes().collect(DATA, find("fire"), 3);
        CompoundTag saved = player.save();
        PlayerData loaded = new PlayerData();
        loaded.load(saved);
        assertEquals(saved, loaded.save());
        assertTrue(loaded.nodes().isWeak(id("water")));
        assertEquals(0, loaded.nodes().collectsLeft(DATA.path(id("wizard")).orElseThrow(), 3));
    }

    @Test
    void aWeakNodeMayBeLearnedAgain() {
        wizard(5);
        player.nodes().learn(id("fire"), true);
        assertEquals(NodeResult.DONE, learn("fire"));
        assertFalse(view("fire").weak());
        assertEquals(NodeResult.ALREADY, learn("fire"));
    }

    @Test
    void theBarKeepsEachPowerInItsPlace() {
        PathDefinition path = DATA.path(id("wizard")).orElseThrow();
        PlayerBars bars = player.bars();
        wizard(20);
        assertEquals(-1, bars.selected(DATA, path));
        ready("fire", "aura", "lava");
        assertEquals(List.of(Optional.of(id("fire")), Optional.empty()), bars.bar(DATA, path), "only powers");
        bars.settle(DATA, path);
        ready("brew");
        bars.settle(DATA, path);
        assertEquals(List.of(Optional.of(id("fire")), Optional.of(id("brew"))), bars.bar(DATA, path), "the new one goes after");
        assertTrue(bars.move(DATA, path, id("brew"), 0));
        assertFalse(bars.move(DATA, path, id("aura"), 0));
        assertFalse(bars.move(DATA, path, id("brew"), 2));
        assertTrue(bars.select(DATA, path, 1));
        assertFalse(bars.select(DATA, path, 2));
        PlayerData loaded = new PlayerData();
        loaded.load(player.save());
        assertEquals(List.of(Optional.of(id("brew")), Optional.of(id("fire"))), loaded.bars().bar(DATA, path));
        assertEquals(1, loaded.bars().selected(DATA, path));
        player.nodes().collect(DATA, find("fire"), 1);
        assertEquals(List.of(Optional.of(id("brew")), Optional.empty()), bars.bar(DATA, path));
        assertEquals(0, bars.selected(DATA, path), "the place is empty: the first with a power");
        ready("fire");
        assertEquals(Optional.of(id("fire")), bars.bar(DATA, path).get(1), "back in its place");
    }

    @Test
    void theBarOfAnotherPathIsShownOnlyToWhoIsInIt() {
        wizard(5);
        PlayerBars bars = player.bars();
        assertFalse(bars.show(DATA, id("smith")));
        player.progress().enter(DATA, id("smith"), List.of());
        assertTrue(bars.show(DATA, id("smith")));
        assertEquals(id("smith"), bars.shown(DATA, path -> true).orElseThrow().id());
        assertEquals(id("wizard"), bars.shown(DATA, path -> path.id().equals(id("wizard"))).orElseThrow().id(), "the smith has no hammer");
        assertTrue(bars.shown(DATA, path -> false).isEmpty());
        player.progress().leave(DATA, id("smith"));
        assertEquals(id("wizard"), bars.shown(DATA, path -> true).orElseThrow().id());
    }

    @Test
    void wrongNodesAreLeftOutWithWhatNeedsThem() {
        Map<ResourceLocation, JsonElement> nodes = new HashMap<>();
        nodes.put(id("good"), json("{'mastery': 't:magic'}"));
        nodes.put(id("a"), json("{'mastery': 't:magic', 'requires': ['t:b']}"));
        nodes.put(id("b"), json("{'mastery': 't:magic', 'requires': ['t:c']}"));
        nodes.put(id("c"), json("{'mastery': 't:magic', 'requires': ['t:a', 't:good']}"));
        nodes.put(id("after"), json("{'mastery': 't:magic', 'requires': ['t:a']}"));
        nodes.put(id("high"), json("{'mastery': 't:magic', 'level': 21}"));
        nodes.put(id("dear"), json("{'mastery': 't:magic', 'points': 21}"));
        nodes.put(id("both"), json("{'mastery': 't:magic', 'power': 't:x', 'upgrades': 't:good'}"));
        nodes.put(id("up"), json("{'mastery': 't:magic', 'upgrades': 't:good'}"));
        nodes.put(id("upup"), json("{'mastery': 't:magic', 'upgrades': 't:up'}"));
        nodes.put(id("other_path"), json("{'mastery': 't:forge', 'requires': ['t:good']}"));
        nodes.put(id("powerless"), json("{'mastery': 't:magic', 'power': 't:nothing'}"));
        nodes.put(id("nowhere"), json("{'mastery': 't:nothing'}"));
        nodes.put(id("weak"), json("{'mastery': 't:magic', 'weak': {'catalyst': [], 'strength': 0.5}}"));
        Map<String, String> problems = new TreeMap<>();
        Definitions read = read(nodes, "", (file, problem) -> problems.put(file.replaceAll(".*/|\\.json", ""), problem));
        assertEquals(List.of(id("good"), id("up")), read.nodes().stream().map(NodeDefinition::id).toList());
        assertEquals(read.nodes().stream().map(NodeDefinition::id).toList(), List.copyOf(read.files().get(Kind.NODE).keySet()));
        for (String one : List.of("a", "b", "c")) {
            assertTrue(problems.get(one).contains("asks for itself"), problems.get(one));
        }
        assertTrue(problems.get("after").contains("t:a does not exist"));
        assertTrue(problems.get("high").contains("stops at 20"));
        assertTrue(problems.get("dear").contains("gives at most 20"));
        assertTrue(problems.get("both").contains("not both"));
        assertTrue(problems.get("upup").contains("is an upgrade too"));
        assertTrue(problems.get("other_path").contains("of another path"));
        assertTrue(problems.get("powerless").contains("the power t:nothing does not exist"));
        assertTrue(problems.get("nowhere").contains("t:nothing does not exist"));
        assertTrue(problems.get("weak").contains("at least one item"));
    }
}
