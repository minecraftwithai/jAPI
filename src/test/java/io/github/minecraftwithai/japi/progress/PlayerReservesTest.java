package io.github.minecraftwithai.japi.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.minecraftwithai.japi.api.Conditions;
import io.github.minecraftwithai.japi.data.DataException;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import io.github.minecraftwithai.japi.progress.PlayerReserves.Change;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PlayerReservesTest {
    private static final ResourceLocation ID = ResourceLocation.parse("t:reserve");
    private static final ResourceLocation WOLF = ResourceLocation.parse("t:wolf");

    private final PlayerReserves player = new PlayerReserves();

    private static ReserveDefinition reserve(String more) throws DataException {
        return ReserveDefinition.read(ID, JsonParser.parseString(("{'path': 't:path', 'max': 100" + more + "}").replace('\'', '"')));
    }

    @Test
    void manaIsSpentAndHeatIsFilled() throws DataException {
        ReserveDefinition mana = reserve("");
        assertEquals(Change.CHANGED, player.use(mana, ID, 100, 30));
        assertEquals(70, player.value(mana, ID, 100));
        assertFalse(player.canUse(mana, ID, 100, 71));
        assertEquals(Change.EXHAUSTED, player.use(mana, ID, 100, 70));
        assertEquals(Change.NONE, player.use(mana, ID, 100, 1));
        assertEquals(Change.RESTED, player.restore(mana, ID, 100, 500));

        PlayerReserves smith = new PlayerReserves();
        ReserveDefinition heat = reserve(", 'use': 'fill'");
        assertEquals(0, smith.value(heat, ID, 100));
        assertEquals(Change.CHANGED, smith.use(heat, ID, 100, 60));
        assertEquals(40, smith.left(heat, ID, 100));
        assertFalse(smith.canUse(heat, ID, 100, 41));
        assertEquals(Change.EXHAUSTED, smith.use(heat, ID, 100, 40));
        assertEquals(Change.RESTED, smith.restore(heat, ID, 100, 100));
    }

    @Test
    void oneThatAllowsGoesToTheLimitButNotFromIt() throws DataException {
        ReserveDefinition mana = reserve(", 'at_limit': 'allow'");
        assertTrue(player.canUse(mana, ID, 100, 500));
        player.use(mana, ID, 100, 500);
        assertEquals(0, player.value(mana, ID, 100));
        assertFalse(player.canUse(mana, ID, 100, 1));
    }

    @Test
    void aFullOneStaysFullWhenTheMaximumGrows() throws DataException {
        ReserveDefinition mana = reserve("");
        assertEquals(200, player.value(mana, ID, 200));
        player.use(mana, ID, 100, 10);
        assertEquals(90, player.value(mana, ID, 200));
        assertEquals(50, player.value(mana, ID, 50), "never over the maximum");
        player.restore(mana, ID, 100, 10);
        assertEquals(200, player.value(mana, ID, 200));
    }

    @Test
    void smallPartsAddUpToTheLimit() throws DataException {
        ReserveDefinition mana = reserve("");
        for (int i = 0; i < 9; i++) {
            player.use(mana, ID, 1, 0.1);
        }
        assertTrue(player.canUse(mana, ID, 1, 0.1));
        assertEquals(Change.EXHAUSTED, player.use(mana, ID, 1, 0.1));
    }

    @Test
    void aKeyedOneHasANumberForEachThing() throws DataException {
        ReserveDefinition essence = reserve(", 'keyed': true, 'start': 0");
        assertEquals(0, player.value(essence, WOLF, 100));
        assertEquals(Set.of(), player.keys(ID));
        player.restore(essence, WOLF, 100, 8);
        assertEquals(Set.of(WOLF), player.keys(ID));
        assertEquals(0, player.value(essence, ResourceLocation.parse("t:cat"), 100));
    }

    @Test
    void theHighestRecoveryCountsUnlessTheyAddUp() throws DataException {
        String recovery = ", 'recovery': [{'amount': 1}, {'amount': 3, 'when': 'japi:in_water'}, {'amount': 9, 'when': 'japi:in_lava'}]";
        Set<ResourceLocation> swimming = Set.of(Conditions.ALWAYS, Conditions.IN_WATER);
        assertEquals(3, PlayerReserves.recovery(reserve(recovery), swimming::contains));
        assertEquals(4, PlayerReserves.recovery(reserve(recovery + ", 'recovery_mix': 'sum'"), swimming::contains));
        assertEquals(0, PlayerReserves.recovery(reserve(recovery), condition -> false));
    }

    @Test
    void savingKeepsValuesAndBonuses() throws DataException {
        ReserveDefinition mana = reserve("");
        player.use(mana, ID, 100, 12.5);
        assertTrue(player.grantBonus(ID, WOLF, 20));
        PlayerReserves loaded = new PlayerReserves();
        loaded.load(player.save());
        assertEquals(87.5, loaded.value(mana, ID, 100));
        assertFalse(loaded.grantBonus(ID, WOLF, 20), "the same origin, after coming back");
        assertEquals(20, loaded.bonus(ID));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
        "'use': 'burn'                                       | must be one of [spend, fill]",
        "'recovery': {'amount': 1}                           | 'recovery' must be a list",
        "'recovery': [{'when': 'japi:calm'}]                 | 'recovery[0].amount' is missing",
        "'recovery': [{'amount': 1, 'when': 'japi:asleep'}]  | no mod registered the condition japi:asleep",
        "'start': 2                                          | 'start' must be a number from 0 to 1",
        "'keyd': true                                        | unknown field 'keyd'",
    })
    void saysWhatIsWrong(String more, String expected) {
        String message = assertThrows(DataException.class, () -> reserve(", " + more)).getMessage();
        assertTrue(message.contains(expected), message);
    }

    @Test
    void timersRunOutAndKeepTheLongest() {
        PlayerTimers timers = new PlayerTimers();
        timers.start(ID, 4);
        timers.start(ID, 2);
        timers.fight(2);
        timers.takeChanged();
        timers.tick();
        assertEquals(3, timers.left(ID));
        assertEquals(0.75f, timers.part(ID));
        assertFalse(timers.takeChanged(), "the client counts by itself");
        timers.fight(1);
        timers.tick();
        assertFalse(timers.fighting());
        assertTrue(timers.takeChanged(), "the end of a fight is told");
        timers.tick();
        timers.tick();
        assertEquals(0, timers.left(ID));
        assertEquals(0f, timers.part(ID));
    }
}
