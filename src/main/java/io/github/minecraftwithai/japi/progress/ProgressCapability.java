package io.github.minecraftwithai.japi.progress;

import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

/** Keeps the progress in the player, and in the file of the player. */
public final class ProgressCapability implements ICapabilitySerializable<CompoundTag> {
    public static final Capability<PlayerProgress> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() { });

    private final PlayerProgress progress = new PlayerProgress();
    private final LazyOptional<PlayerProgress> holder = LazyOptional.of(() -> progress);

    public static Optional<PlayerProgress> of(ServerPlayer player) {
        return player.getCapability(CAPABILITY).resolve();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        return CAPABILITY.orEmpty(capability, holder);
    }

    @Override
    public CompoundTag serializeNBT() {
        return progress.save();
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        progress.load(tag);
    }
}
