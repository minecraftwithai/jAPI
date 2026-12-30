package io.github.minecraftwithai.japi;

import net.minecraftforge.common.ForgeConfigSpec;

/** {@code serverconfig/japi-server.toml} of each world. Forge sends it to the clients. */
public final class JapiConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.IntValue COMBAT_SECONDS = BUILDER
            .comment("How long a fight lasts after the last hit, in seconds. A path may have its own.")
            .defineInRange("combat_seconds", 8, 0, 3600);
    private static final ForgeConfigSpec.DoubleValue EXPERIENCE = multiplier("experience", "The experience of every mastery");
    private static final ForgeConfigSpec.DoubleValue COST = multiplier("cost", "What powers take from every reserve");
    private static final ForgeConfigSpec.DoubleValue RECOVERY = multiplier("recovery", "How fast every reserve comes back");
    private static final ForgeConfigSpec.DoubleValue COOLDOWN = multiplier("cooldown", "The cooldown of every power");

    private static final ForgeConfigSpec.BooleanValue GRIEFING = BUILDER
            .comment("Whether powers may explode, burn and flood. The game rule mobGriefing must allow it too.")
            .define("griefing", true);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private JapiConfig() {
    }

    public static int combatSeconds() {
        return SPEC.isLoaded() ? COMBAT_SECONDS.get() : COMBAT_SECONDS.getDefault();
    }

    public static double experience() {
        return get(EXPERIENCE);
    }

    public static double cost() {
        return get(COST);
    }

    public static double recovery() {
        return get(RECOVERY);
    }

    public static double cooldown() {
        return get(COOLDOWN);
    }

    public static boolean griefing() {
        return SPEC.isLoaded() ? GRIEFING.get() : GRIEFING.getDefault();
    }

    private static ForgeConfigSpec.DoubleValue multiplier(String name, String what) {
        return BUILDER.comment(what + " is multiplied by this.").defineInRange(name + "_multiplier", 1.0, 0.0, 100.0);
    }

    /** The configuration belongs to a world: outside of one, the defaults. */
    private static double get(ForgeConfigSpec.DoubleValue value) {
        return SPEC.isLoaded() ? value.get() : value.getDefault();
    }
}
