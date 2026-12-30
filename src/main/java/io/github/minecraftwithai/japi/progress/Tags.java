package io.github.minecraftwithai.japi.progress;

import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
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
}
