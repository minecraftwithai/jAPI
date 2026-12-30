package io.github.minecraftwithai.japi.testmod;

import io.github.minecraftwithai.japi.api.Modifier;
import io.github.minecraftwithai.japi.api.Stat;
import io.github.minecraftwithai.japi.api.event.GatherModifiersEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

/** A mod that uses jAPI as any other would: a mage with three positions and a smith with none. */
@Mod(TestMod.ID)
public final class TestMod {
    public static final String ID = "japi_test";

    static final ResourceLocation MAGE = id("mage");
    static final ResourceLocation SMITH = id("smith");
    static final ResourceLocation SPELLS = id("spells");
    static final ResourceLocation BREWS = id("brews");
    static final ResourceLocation SHAPES = id("shapes");
    static final ResourceLocation FORGE = id("forge");
    static final ResourceLocation CAST = id("cast");
    static final ResourceLocation HAMMER = id("hammer");
    static final ResourceLocation MANA = id("mana");
    static final ResourceLocation ESSENCE = id("essence");
    static final ResourceLocation HEAT = id("heat");
    static final ResourceLocation FIREBALL = id("fireball");
    static final ResourceLocation FIRE = id("fire");
    static final ResourceLocation LEVITATE = id("levitate");
    static final ResourceLocation LAVA = id("lava");
    static final ResourceLocation SMOKE = id("smoke");
    static final ResourceLocation STORM = id("storm");
    static final ResourceLocation CALM_MIND = id("calm_mind");
    static final ResourceLocation FORBIDDEN = id("forbidden");
    static final ResourceLocation BREW = id("brew");
    static final ResourceLocation TEMPER = id("temper");
    static final ResourceLocation BELLOWS = id("bellows");

    /** Who holds a blaze rod pays 20% less for fire, as the wand of a mod would do. */
    public TestMod() {
        TestPowers.register();
        MinecraftForge.EVENT_BUS.addListener((GatherModifiersEvent event) -> {
            if (event.getEntity().getMainHandItem().is(Items.BLAZE_ROD)) {
                event.add(Modifier.percent(id("ember_wand"), Stat.COST, -0.2).onlyFor(FIRE));
            }
        });
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ID, name);
    }
}
