package io.github.minecraftwithai.japi.progress;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

/** Reading saved maps whose names are ids. A name that is not an id is left out. */
final class Tags {
    private Tags() {
    }

    static void each(CompoundTag tag, BiConsumer<ResourceLocation, CompoundTag> action) {
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                action.accept(id, tag.getCompound(key));
            }
        }
    }

    static ListTag list(Iterable<ResourceLocation> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id.toString())));
        return list;
    }

    static List<ResourceLocation> ids(CompoundTag tag, String name) {
        return tag.getList(name, Tag.TAG_STRING).stream().map(id -> ResourceLocation.tryParse(id.getAsString()))
                .filter(Objects::nonNull).toList();
    }
}
