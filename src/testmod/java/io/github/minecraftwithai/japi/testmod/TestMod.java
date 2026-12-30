package io.github.minecraftwithai.japi.testmod;

import net.minecraft.resources.ResourceLocation;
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

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(ID, name);
    }
}
