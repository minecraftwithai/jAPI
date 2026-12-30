package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;

/**
 * Reads the fields of a JSON object and complains about whatever is wrong, unknown names included: a typo in an
 * optional field would otherwise pass in silence.
 */
final class Fields {
    private final JsonObject json;
    private final String where;
    private final Set<String> known = new HashSet<>();

    private Fields(JsonObject json, String where) {
        this.json = json;
        this.where = where;
    }

    static Fields of(JsonElement json, String where) throws DataException {
        if (json == null || !json.isJsonObject()) {
            throw new DataException((where.isEmpty() ? "the file" : "'" + where + "'") + " must be an object {...}");
        }
        return new Fields(json.getAsJsonObject(), where);
    }

    boolean has(String name) {
        known.add(name);
        return json.has(name);
    }

    /** For the files of the tools, which write null for what is not there. */
    boolean hasValue(String name) {
        return has(name) && !json.get(name).isJsonNull();
    }

    JsonElement get(String name) throws DataException {
        if (!has(name)) {
            throw new DataException("'" + path(name) + "' is missing");
        }
        return json.get(name);
    }

    Fields object(String name) throws DataException {
        return of(get(name), path(name));
    }

    boolean bool(String name, boolean fallback) throws DataException {
        if (!has(name)) {
            return fallback;
        }
        if (json.get(name) instanceof JsonPrimitive value && value.isBoolean()) {
            return value.getAsBoolean();
        }
        throw new DataException("'" + path(name) + "' must be true or false");
    }

    double number(String name, double min, double max) throws DataException {
        return number(get(name), path(name), min, max);
    }

    double number(String name, double fallback, double min, double max) throws DataException {
        return has(name) ? number(name, min, max) : fallback;
    }

    int integer(String name, int fallback, int min, int max) throws DataException {
        return has(name) ? integer(json.get(name), path(name), min, max) : fallback;
    }

    List<Integer> integers(String name, int min, int max) throws DataException {
        List<Integer> values = new ArrayList<>();
        for (JsonElement element : array(name)) {
            values.add(integer(element, path(name), min, max));
        }
        return List.copyOf(values);
    }

    List<Double> numbers(String name, double min, double max) throws DataException {
        List<Double> values = new ArrayList<>();
        for (JsonElement element : array(name)) {
            values.add(number(element, path(name), min, max));
        }
        return values;
    }

    /** A list of lists with two things each. It may be empty. */
    List<List<JsonElement>> pairs(String name) throws DataException {
        List<List<JsonElement>> pairs = new ArrayList<>();
        if (get(name).isJsonArray()) {
            for (JsonElement pair : json.getAsJsonArray(name)) {
                if (pair.isJsonArray() && pair.getAsJsonArray().size() == 2) {
                    pairs.add(pair.getAsJsonArray().asList());
                }
            }
            if (pairs.size() == json.getAsJsonArray(name).size()) {
                return pairs;
            }
        }
        throw new DataException("'" + path(name) + "' must be a list such as [[0, 1], [1, 0]]");
    }

    /** With the opacity in front, as the game wants it. */
    static int color(JsonElement element, String where) throws DataException {
        String color = element.isJsonPrimitive() ? element.getAsString() : "";
        if (!color.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            throw new DataException("'" + where + "' must be such as \"#ffcc00\", not " + element);
        }
        int alpha = color.length() == 9 ? Integer.parseInt(color.substring(7), 16) : 255;
        return alpha << 24 | Integer.parseInt(color.substring(1, 7), 16);
    }

    ResourceLocation id(String name) throws DataException {
        JsonElement element = get(name);
        ResourceLocation id = element instanceof JsonPrimitive value && value.isString() ? parse(value.getAsString()) : null;
        if (id == null) {
            throw new DataException("'" + path(name) + "' must be an id such as \"mod:name\", not " + element);
        }
        return id;
    }

    /** One of some words. */
    String word(String name, String fallback, String... words) throws DataException {
        if (!has(name)) {
            return fallback;
        }
        if (json.get(name) instanceof JsonPrimitive value && value.isString() && List.of(words).contains(value.getAsString())) {
            return value.getAsString();
        }
        throw new DataException("'" + path(name) + "' must be one of " + List.of(words) + ", not " + json.get(name));
    }

    /** One of the constants of an enum, in lower case. @param fallback null for a field that cannot be missing */
    <T extends Enum<T>> T constant(String name, T fallback, Class<T> type) throws DataException {
        if (fallback != null && !has(name)) {
            return fallback;
        }
        String value = text(name, null);
        for (T constant : type.getEnumConstants()) {
            if (constant.name().toLowerCase(Locale.ROOT).equals(value)) {
                return constant;
            }
        }
        throw new DataException("'" + path(name) + "' cannot be \"" + value + "\"");
    }

    /** @param fallback null for a field that cannot be missing */
    String text(String name, String fallback) throws DataException {
        if (fallback != null && !has(name)) {
            return fallback;
        }
        if (get(name) instanceof JsonPrimitive value && value.isString()) {
            return value.getAsString();
        }
        throw new DataException("'" + path(name) + "' must be a text");
    }

    /** The objects of a list, which may be empty. */
    List<Fields> objects(String name) throws DataException {
        JsonElement list = get(name);
        if (!list.isJsonArray()) {
            throw new DataException("'" + path(name) + "' must be a list");
        }
        List<Fields> values = new ArrayList<>();
        for (JsonElement element : list.getAsJsonArray()) {
            values.add(of(element, path(name) + "[" + values.size() + "]"));
        }
        return values;
    }

    /** Numbers under ids: {@code {"mod:name": 10}}. */
    Map<ResourceLocation, Double> numbersById(double min, double max) throws DataException {
        Map<ResourceLocation, Double> values = new LinkedHashMap<>();
        for (String name : json.keySet()) {
            ResourceLocation id = id(name, where);
            values.put(id, number(name, min, max));
        }
        return values;
    }

    /** Numbers under any name: {@code {"distance": 1.5}}. */
    Map<String, Double> numbersByName(double min, double max) throws DataException {
        Map<String, Double> values = new LinkedHashMap<>();
        for (String name : json.keySet()) {
            values.put(name, number(name, min, max));
        }
        return values;
    }

    List<ResourceLocation> ids(String name) throws DataException {
        List<ResourceLocation> values = new ArrayList<>();
        for (JsonElement element : array(name)) {
            ResourceLocation id = element instanceof JsonPrimitive value && value.isString() ? parse(value.getAsString()) : null;
            if (id == null) {
                throw new DataException("'" + path(name) + "' must have ids such as \"mod:name\", not " + element);
            }
            if (values.contains(id)) {
                throw new DataException("'" + path(name) + "' has " + id + " twice");
            }
            values.add(id);
        }
        return List.copyOf(values);
    }

    Set<String> keys() {
        return json.keySet();
    }

    /** Every name of the object, which must be ids. */
    List<ResourceLocation> names() throws DataException {
        List<ResourceLocation> names = new ArrayList<>();
        for (String name : json.keySet()) {
            names.add(id(name, where));
        }
        return names;
    }

    /** The fields whose names are ids: {@code {"mod:name": {...}}}. */
    Map<ResourceLocation, Fields> byId() throws DataException {
        Map<ResourceLocation, Fields> values = new LinkedHashMap<>();
        for (String name : json.keySet()) {
            values.put(id(name, where), object(name));
        }
        return values;
    }

    /** Call it last: fails if the object has a field nobody asked for. */
    void end() throws DataException {
        Set<String> unknown = new TreeSet<>(json.keySet());
        unknown.removeAll(known);
        if (!unknown.isEmpty()) {
            throw new DataException("unknown field '" + path(unknown.iterator().next()) + "'; the fields here are "
                    + new TreeSet<>(known));
        }
    }

    private Iterable<JsonElement> array(String name) throws DataException {
        JsonElement value = get(name);
        if (!value.isJsonArray() || value.getAsJsonArray().isEmpty()) {
            throw new DataException("'" + path(name) + "' must be a list with at least one value");
        }
        return value.getAsJsonArray();
    }

    /** The name with all that is above it, for the messages. */
    String path(String name) {
        return where.isEmpty() ? name : where + "." + name;
    }

    private static ResourceLocation id(String text, String where) throws DataException {
        ResourceLocation id = parse(text);
        if (id == null) {
            throw new DataException((where.isEmpty() ? "the file" : "'" + where + "'")
                    + " must have ids such as \"mod:name\", not \"" + text + "\"");
        }
        return id;
    }

    /** An id must say its mod: without it the game would read "minecraft:name", which is never what was meant. */
    private static ResourceLocation parse(String text) {
        return text.indexOf(':') > 0 ? ResourceLocation.tryParse(text) : null;
    }

    static double number(JsonElement element, String where, double min, double max) throws DataException {
        if (element instanceof JsonPrimitive value && value.isNumber()) {
            double number = value.getAsDouble();
            if (number >= min && number <= max) {
                return number;
            }
        }
        throw new DataException("'" + where + "' must be a number from " + text(min) + " to " + text(max) + ", not " + element);
    }

    private static int integer(JsonElement element, String where, int min, int max) throws DataException {
        double number = number(element, where, min, max);
        if (number != Math.rint(number)) {
            throw new DataException("'" + where + "' must be a whole number, not " + element);
        }
        return (int) number;
    }

    private static String text(double number) {
        return number == Math.rint(number) && Math.abs(number) < 1e15 ? Long.toString((long) number) : Double.toString(number);
    }
}
