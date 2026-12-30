package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import io.github.minecraftwithai.japi.api.Conditions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/reserve/<name>.json}: a number that is used and comes back, such as mana, breath or heat.
 *
 * @param path        who has it: it sleeps with the path
 * @param base        the maximum at level 0
 * @param perLevel    what each active level of a mastery adds to the maximum
 * @param start       the part of the maximum a player begins with, from 0 to 1
 * @param fills       false: using takes from it (mana). True: using adds to it (heat), and it rests at 0
 * @param blocks      whether a use that does not fit is refused; if not, it goes to the limit and stops there
 * @param keyed       whether there is one for each thing, such as one for each species
 * @param recoveries  how it goes back to rest
 * @param sumRecovery whether recoveries that apply together add up; if not, the highest one counts
 */
public record ReserveDefinition(ResourceLocation id, ResourceLocation path, double base,
                                Map<ResourceLocation, Double> perLevel, double start, boolean fills, boolean blocks,
                                boolean keyed, List<Recovery> recoveries, boolean sumRecovery) {
    private static final double MAX = 1e9;

    /** @param amount for each second in which the condition is true */
    public record Recovery(double amount, ResourceLocation when) {
    }

    public static ReserveDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        double base;
        Map<ResourceLocation, Double> perLevel = Map.of();
        if (fields.has("max") && fields.get("max").isJsonObject()) {
            Fields max = fields.object("max");
            base = max.number("base", 0, 0, MAX);
            if (max.has("per_level")) {
                perLevel = Map.copyOf(max.object("per_level").numbersById(0, MAX));
            }
            max.end();
        } else {
            base = fields.number("max", 0, MAX);
        }
        if (base == 0 && perLevel.isEmpty()) {
            throw new DataException("'max' is always 0");
        }
        boolean fills = fields.word("use", "spend", "spend", "fill").equals("fill");
        List<Recovery> recoveries = new ArrayList<>();
        if (fields.has("recovery")) {
            for (Fields one : fields.objects("recovery")) {
                Recovery recovery = new Recovery(one.number("amount", 0, MAX),
                        one.has("when") ? one.id("when") : Conditions.ALWAYS);
                one.end();
                if (!Conditions.exists(recovery.when())) {
                    throw new DataException("no mod registered the condition " + recovery.when()
                            + "; the ones that exist are " + Conditions.names());
                }
                recoveries.add(recovery);
            }
        }
        ReserveDefinition reserve = new ReserveDefinition(id, fields.id("path"), base, perLevel,
                fields.number("start", fills ? 0 : 1, 0, 1), fills,
                fields.word("at_limit", "block", "block", "allow").equals("block"), fields.bool("keyed", false),
                List.copyOf(recoveries), fields.word("recovery_mix", "highest", "highest", "sum").equals("sum"));
        fields.end();
        return reserve;
    }

    /** Where it stops when nobody uses it. */
    public double rest(double max) {
        return fills ? 0 : max;
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("reserve", id));
    }
}
