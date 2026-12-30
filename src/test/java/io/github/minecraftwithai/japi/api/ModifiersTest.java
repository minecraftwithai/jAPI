package io.github.minecraftwithai.japi.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class ModifiersTest {
    private static final ResourceLocation WAND = id("wand");
    private static final ResourceLocation ARMOR = id("armor");
    private static final ResourceLocation RING = id("ring");
    private static final ResourceLocation FIRE = id("fire");
    private static final ResourceLocation SCHOOL = id("school");

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("t", name);
    }

    private static double cost(Modifier... modifiers) {
        return new Modifiers(List.of(modifiers)).apply(Stat.COST, 100, Set.of(id("fireball"), FIRE));
    }

    @Test
    void differentGroupsAddUp() {
        assertEquals(100, cost());
        assertEquals(75, cost(Modifier.percent(WAND, Stat.COST, -0.15), Modifier.percent(ARMOR, Stat.COST, -0.1)));
        assertEquals(95, cost(Modifier.percent(WAND, Stat.COST, -0.15), Modifier.flat(ARMOR, Stat.COST, 10)));
    }

    @Test
    void inOneGroupOnlyTheStrongestCounts() {
        Modifier wand = Modifier.percent(WAND, Stat.COST, -0.15).inGroup(SCHOOL);
        Modifier armor = Modifier.percent(ARMOR, Stat.COST, -0.1).inGroup(SCHOOL);
        Modifier ring = Modifier.flat(RING, Stat.COST, -20).inGroup(SCHOOL);
        assertEquals(85, cost(wand, armor));
        assertEquals(85, cost(armor, wand));
        assertEquals(80, cost(armor, wand, ring), "20 is more than 15% of 100");
        assertEquals(90, cost(wand, armor.withPriority(1), ring), "the priority comes first");
    }

    @Test
    void aTargetLeavesTheOthersAlone() {
        assertEquals(50, cost(Modifier.percent(WAND, Stat.COST, -0.5).onlyFor(FIRE)));
        assertEquals(100, cost(Modifier.percent(WAND, Stat.COST, -0.5).onlyFor(id("ice"))));
        assertEquals(100, cost(Modifier.percent(WAND, Stat.RANGE, -0.5)));
    }

    @Test
    void theResultIsNeverNegative() {
        assertEquals(0, cost(Modifier.percent(WAND, Stat.COST, -0.8), Modifier.percent(ARMOR, Stat.COST, -0.8)));
        assertThrows(IllegalArgumentException.class, () -> Modifier.flat(WAND, Stat.COST, Double.NaN));
    }
}
