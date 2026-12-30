package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import io.github.minecraftwithai.japi.JapiConfig;
import io.github.minecraftwithai.japi.JapiMod;
import io.github.minecraftwithai.japi.api.CostContext;
import io.github.minecraftwithai.japi.api.CostPart;
import io.github.minecraftwithai.japi.api.CostTypes;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.api.Reserves;
import io.github.minecraftwithai.japi.api.Stat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.CraftingHelper;

/**
 * What a use takes, all together: {@code {"magi:mana": 25, "japi:item": {"item": "minecraft:paper"}}}. Each name is a
 * reserve, a kind of jAPI ({@code japi:item}, {@code japi:health}, {@code japi:food}) or a kind of a mod.
 */
public record Cost(List<CostPart> parts) {
    public static final Cost FREE = new Cost(List.of());
    private static final double MAX = 1e9;

    public Cost {
        parts = List.copyOf(parts);
    }

    /** @param definitions to know which names are reserves */
    public static Cost read(JsonElement json, Definitions definitions) throws DataException {
        Fields fields = Fields.of(json, "cost");
        List<CostPart> parts = new ArrayList<>();
        for (ResourceLocation id : fields.names()) {
            JsonElement value = fields.get(id.toString());
            ReserveDefinition reserve = definitions.reserve(id).orElse(null);
            CostTypes.Reader type = CostTypes.get(id).orElse(null);
            if (reserve != null) {
                parts.add(ReserveCost.read(reserve, fields));
            } else if (type != null) {
                parts.add(type.read(value));
            } else if (id.getNamespace().equals(JapiMod.ID)) {
                parts.add(switch (id.getPath()) {
                    case "item" -> ItemCost.read(value);
                    case "health" -> new HealthCost((float) fields.number(id.toString(), 0, MAX));
                    case "food" -> new FoodCost(fields.integer(id.toString(), 0, 0, 20));
                    default -> throw unknown(id);
                });
            } else {
                throw unknown(id);
            }
        }
        return new Cost(parts);
    }

    private static DataException unknown(ResourceLocation id) {
        return new DataException("'cost." + id + "' is not a reserve that exists, nor japi:item, japi:health, japi:food "
                + "or a cost that a mod registered");
    }

    private static Component lacks(String what, Object... values) {
        return Component.translatable("japi.cost." + what, values);
    }

    /** {@code 25}, or {@code {"base": 40, "per": {"distance": 1}, "key": "minecraft:wolf"}}. */
    public record ReserveCost(ReserveDefinition reserve, double base, Map<String, Double> per,
                              Optional<ResourceLocation> key) implements CostPart {
        static ReserveCost read(ReserveDefinition reserve, Fields parent) throws DataException {
            String name = reserve.id().toString();
            if (!parent.get(name).isJsonObject()) {
                return new ReserveCost(reserve, parent.number(name, 0, MAX), Map.of(), Optional.empty());
            }
            Fields fields = parent.object(name);
            ReserveCost cost = new ReserveCost(reserve, fields.number("base", 0, 0, MAX),
                    fields.has("per") ? Map.copyOf(fields.object("per").numbersByName(0, MAX)) : Map.of(),
                    fields.has("key") ? Optional.of(fields.id("key")) : Optional.empty());
            fields.end();
            if (cost.key.isPresent() && !reserve.keyed()) {
                throw new DataException("'cost." + name + ".key': the reserve " + name + " is not keyed");
            }
            return cost;
        }

        @Override
        public Optional<Component> missing(ServerPlayer player, CostContext context) {
            for (String number : per.keySet()) {
                if (!context.numbers().containsKey(number)) {
                    return Optional.of(lacks("number", context.power().toString(), number));
                }
            }
            return Reserves.canUse(player, reserve.id(), key(context), amount(player, context)) ? Optional.empty()
                    : Optional.of(lacks(reserve.fills() ? "reserve_full" : "reserve", reserve.name()));
        }

        @Override
        public void pay(ServerPlayer player, CostContext context) {
            Reserves.use(player, reserve.id(), key(context), amount(player, context));
        }

        /** With the modifiers of the player and the configuration of the server. */
        public double amount(ServerPlayer player, CostContext context) {
            double amount = base;
            for (Map.Entry<String, Double> number : per.entrySet()) {
                amount += number.getValue() * Math.max(0, context.numbers().getOrDefault(number.getKey(), 0.0));
            }
            return Modifiers.of(player).apply(Stat.COST, amount, context.about()) * JapiConfig.cost();
        }

        /** A keyed reserve with no key falls on its own id, which no keyed reserve accepts: it cannot be paid. */
        private ResourceLocation key(CostContext context) {
            return reserve.keyed() ? key.or(context::key).orElse(reserve.id()) : reserve.id();
        }
    }

    /** From the inventory and the other hand, never from what is worn. One item or a list of them. */
    record ItemCost(List<Wanted> items) implements CostPart {
        record Wanted(Ingredient item, int count) {
        }

        static ItemCost read(JsonElement json) throws DataException {
            JsonArray list = new JsonArray();
            if (json.isJsonArray()) {
                list = json.getAsJsonArray();
            } else {
                list.add(json);
            }
            List<Wanted> items = new ArrayList<>();
            for (JsonElement one : list) {
                int count = Fields.of(one, "cost.japi:item").integer("count", 1, 1, 64 * 36);
                try {
                    items.add(new Wanted(CraftingHelper.getIngredient(one, false), count));
                } catch (JsonParseException e) {
                    throw new DataException("'cost.japi:item': " + e.getMessage());
                }
            }
            return new ItemCost(List.copyOf(items));
        }

        @Override
        public Optional<Component> missing(ServerPlayer player, CostContext context) {
            int[] left = counts(player.getInventory());
            for (Wanted wanted : items) {
                if (!take(player.getInventory(), wanted, left)) {
                    ItemStack[] examples = wanted.item().getItems();
                    return Optional.of(lacks("item", wanted.count(),
                            examples.length > 0 ? examples[0].getHoverName() : Component.literal("?")));
                }
            }
            return Optional.empty();
        }

        @Override
        public void pay(ServerPlayer player, CostContext context) {
            Inventory inventory = player.getInventory();
            int[] left = counts(inventory);
            for (Wanted wanted : items) {
                take(inventory, wanted, left);
            }
            for (int slot = 0; slot < left.length; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (usable(slot) && stack.getCount() > left[slot]) {
                    stack.setCount(left[slot]);
                }
            }
            inventory.setChanged();
        }

        /** Takes from the counts, not from the inventory: two items of a cost may want the same stack. */
        private static boolean take(Inventory inventory, Wanted wanted, int[] left) {
            int missing = wanted.count();
            for (int slot = 0; slot < left.length && missing > 0; slot++) {
                if (left[slot] > 0 && wanted.item().test(inventory.getItem(slot))) {
                    int taken = Math.min(missing, left[slot]);
                    left[slot] -= taken;
                    missing -= taken;
                }
            }
            return missing == 0;
        }

        private static int[] counts(Inventory inventory) {
            int[] counts = new int[inventory.getContainerSize()];
            for (int slot = 0; slot < counts.length; slot++) {
                counts[slot] = usable(slot) ? inventory.getItem(slot).getCount() : 0;
            }
            return counts;
        }

        private static boolean usable(int slot) {
            return slot < Inventory.INVENTORY_SIZE || slot == Inventory.SLOT_OFFHAND;
        }
    }

    /** In half hearts. It never kills. */
    record HealthCost(float amount) implements CostPart {
        @Override
        public Optional<Component> missing(ServerPlayer player, CostContext context) {
            return player.getHealth() > amount ? Optional.empty() : Optional.of(lacks("health"));
        }

        @Override
        public void pay(ServerPlayer player, CostContext context) {
            player.setHealth(player.getHealth() - amount);
        }
    }

    /** In half drumsticks. */
    record FoodCost(int amount) implements CostPart {
        @Override
        public Optional<Component> missing(ServerPlayer player, CostContext context) {
            return player.getFoodData().getFoodLevel() >= amount ? Optional.empty() : Optional.of(lacks("food"));
        }

        @Override
        public void pay(ServerPlayer player, CostContext context) {
            player.getFoodData().setFoodLevel(player.getFoodData().getFoodLevel() - amount);
        }
    }
}
