package io.github.minecraftwithai.japi.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.CraftingHelper;

/**
 * Items that are taken together, from the inventory and the other hand, never from what is worn. In a file, one item
 * or a list: {@code {"item": "minecraft:paper", "count": 2}}, or {@code "tag"} in the place of {@code "item"}.
 */
public record ItemList(List<Wanted> items) {
    public record Wanted(Ingredient item, int count) {
        public Component describe() {
            ItemStack[] examples = item.getItems();
            Component name = examples.length > 0 ? examples[0].getHoverName() : Component.literal("?");
            return count == 1 ? name : Component.translatable("japi.item", count, name);
        }
    }

    static ItemList read(JsonElement json, String where) throws DataException {
        List<JsonElement> list = json.isJsonArray() ? json.getAsJsonArray().asList() : List.of(json);
        if (list.isEmpty()) {
            throw new DataException("'" + where + "' must have at least one item");
        }
        List<Wanted> items = new ArrayList<>();
        for (JsonElement one : list) {
            int count = Fields.of(one, where).integer("count", 1, 1, 64 * 36);
            items.add(new Wanted(ingredient(one, where), count));
        }
        return new ItemList(List.copyOf(items));
    }

    static Ingredient ingredient(JsonElement json, String where) throws DataException {
        try {
            return CraftingHelper.getIngredient(json, false);
        } catch (JsonParseException e) {
            throw new DataException("'" + where + "': " + e.getMessage());
        }
    }

    /** The first item the player lacks. */
    public Optional<Wanted> missing(Player player) {
        int[] left = counts(player.getInventory());
        return items.stream().filter(wanted -> !take(player.getInventory(), wanted, left)).findFirst();
    }

    /** Ask {@link #missing} first. */
    public void take(Player player) {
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

    /** Takes from the counts, not from the inventory: two items of the list may want the same stack. */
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
