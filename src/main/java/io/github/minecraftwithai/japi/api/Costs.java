package io.github.minecraftwithai.japi.api;

import io.github.minecraftwithai.japi.data.Cost;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Paying for a power: all of it or nothing. */
public final class Costs {
    private Costs() {
    }

    /** What the player lacks, to be shown; empty for who can pay. Nobody pays in creative mode. */
    public static List<Component> missing(ServerPlayer player, Cost cost, CostContext context) {
        return player.getAbilities().instabuild ? List.of()
                : cost.parts().stream().flatMap(part -> part.missing(player, context).stream()).toList();
    }

    /** Pays if the player can. @return what is missing: if there is something, nothing was taken */
    public static List<Component> pay(ServerPlayer player, Cost cost, CostContext context) {
        List<Component> missing = missing(player, cost, context);
        if (missing.isEmpty() && !player.getAbilities().instabuild) {
            cost.parts().forEach(part -> part.pay(player, context));
        }
        return missing;
    }
}
