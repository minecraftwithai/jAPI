package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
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

    List<ResourceLocation> ids(String name) throws DataException {
        List<ResourceLocation> values = new ArrayList<>();
        for (JsonElement element : array(name)) {
            ResourceLocation id = element instanceof JsonPrimitive value && value.isString() ? id(value.getAsString()) : null;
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

    /** The fields whose names are ids: {@code {"mod:name": {...}}}. */
    Map<ResourceLocation, Fields> byId() throws DataException {
        Map<ResourceLocation, Fields> values = new LinkedHashMap<>();
        for (String name : json.keySet()) {
            ResourceLocation id = id(name);
            if (id == null) {
                throw new DataException("'" + where + "' must have ids such as \"mod:name\", not \"" + name + "\"");
            }
            values.put(id, object(name));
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

    private String path(String name) {
        return where.isEmpty() ? name : where + "." + name;
    }

    /** An id must say its mod: without it the game would read "minecraft:name", which is never what was meant. */
    private static ResourceLocation id(String text) {
        return text.indexOf(':') > 0 ? ResourceLocation.tryParse(text) : null;
    }

    private static double number(JsonElement element, String where, double min, double max) throws DataException {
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
