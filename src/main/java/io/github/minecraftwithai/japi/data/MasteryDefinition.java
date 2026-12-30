package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<mod>/japi/mastery/<name>.json}: a track with its own level.
 *
 * @param caps       the highest level in each position, from the first; positions after the last value use the last
 * @param startLevel the level of who has just entered the path
 * @param points     how many points each active level gives
 * @param unlisted   the rule of a source that is not in {@code sources}
 * @param icon       of its tab in the tree
 */
public record MasteryDefinition(ResourceLocation id, List<Integer> caps, int startLevel, int points, LevelCurve curve,
                                Map<ResourceLocation, SourceRule> sources, SourceRule unlisted,
                                Optional<Icon> icon) {
    public static final int MAX_LEVEL = 1000;

    public static MasteryDefinition read(ResourceLocation id, JsonElement json) throws DataException {
        Fields fields = Fields.of(json, "");
        if (fields.has("cap") == fields.has("caps")) {
            throw new DataException("write 'cap' (one number) or 'caps' (one for each position)");
        }
        List<Integer> caps = fields.has("caps") ? fields.integers("caps", 1, MAX_LEVEL)
                : List.of(fields.integer("cap", 1, 1, MAX_LEVEL));
        int highest = highest(caps);
        int start = fields.integer("start_level", 1, 0, highest);
        int points = fields.integer("points_per_level", 1, 0, 100);
        LevelCurve curve = LevelCurve.read(fields, "curve", highest);
        RepeatRule repeat = fields.has("repeat") ? RepeatRule.read(fields.object("repeat")) : RepeatRule.NONE;
        Map<ResourceLocation, SourceRule> sources = new LinkedHashMap<>();
        if (fields.has("sources")) {
            for (Map.Entry<ResourceLocation, Fields> source : fields.object("sources").byId().entrySet()) {
                sources.put(source.getKey(), SourceRule.read(source.getValue(), repeat));
            }
        }
        Optional<Icon> icon = Icon.read(fields);
        fields.end();
        return new MasteryDefinition(id, caps, start, points, curve, Map.copyOf(sources),
                new SourceRule(0, Double.POSITIVE_INFINITY, repeat), icon);
    }

    /** The highest level in a position. The first position is 0. */
    public int cap(int position) {
        return caps.get(Math.min(position, caps.size() - 1));
    }

    /** The highest level anyone can have, in the best position. */
    public int highest() {
        return highest(caps);
    }

    private static int highest(List<Integer> caps) {
        return caps.stream().mapToInt(Integer::intValue).max().orElseThrow();
    }

    public SourceRule source(ResourceLocation source) {
        return sources.getOrDefault(source, unlisted);
    }

    public Component name() {
        return Component.translatable(Util.makeDescriptionId("mastery", id));
    }
}
