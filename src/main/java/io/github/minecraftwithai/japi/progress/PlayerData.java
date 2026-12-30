package io.github.minecraftwithai.japi.progress;

import io.github.minecraftwithai.japi.api.MasteryView;
import io.github.minecraftwithai.japi.api.Modifiers;
import io.github.minecraftwithai.japi.api.Stat;
import io.github.minecraftwithai.japi.data.Definitions;
import io.github.minecraftwithai.japi.data.ReserveDefinition;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Everything jAPI keeps of one player. */
public final class PlayerData {
    /** Of the saved format. Add one when it changes, and convert the old one in {@link #load}. */
    private static final int VERSION = 1;

    private final PlayerProgress progress = new PlayerProgress();
    private final PlayerNodes nodes = new PlayerNodes(progress);
    private final PlayerBars bars = new PlayerBars(progress, nodes);
    private final PlayerPowers powers = new PlayerPowers();
    private final PlayerReserves reserves = new PlayerReserves();
    private final PlayerTimers timers = new PlayerTimers();
    /** The last modifiers the client heard of. Not saved. */
    private Modifiers sentModifiers;
    private boolean gathering;
    /** Where the tree is open to be changed. Not saved. */
    private TreePermit treePermit;

    /** @param holds whether the player is still at the place that opened the tree */
    public record TreePermit(ResourceLocation path, Predicate<ServerPlayer> holds) {
    }

    public static Optional<PlayerData> of(ServerPlayer player) {
        return player.getCapability(DataCapability.CAPABILITY).resolve();
    }

    /** The data of a player that must have it. */
    public static PlayerData require(ServerPlayer player) {
        return of(player).orElseThrow(() -> new IllegalStateException(
                "the player was removed: change the data of the one that took its place"));
    }

    public PlayerProgress progress() {
        return progress;
    }

    public PlayerNodes nodes() {
        return nodes;
    }

    public PlayerBars bars() {
        return bars;
    }

    public PlayerPowers powers() {
        return powers;
    }

    public PlayerReserves reserves() {
        return reserves;
    }

    public PlayerTimers timers() {
        return timers;
    }

    public Optional<TreePermit> treePermit() {
        return Optional.ofNullable(treePermit);
    }

    /** @param permit null for none */
    public void setTreePermit(TreePermit permit) {
        treePermit = permit;
    }

    /** Runs a question to the mods about modifiers. One asked inside another gets none, instead of going forever. */
    public Modifiers gather(Supplier<Modifiers> question) {
        if (gathering) {
            return Modifiers.NONE;
        }
        gathering = true;
        try {
            return question.get();
        } finally {
            gathering = false;
        }
    }

    /** The maximum of a reserve: the file, the active levels, the permanent bonuses and then the modifiers. */
    public double max(Definitions definitions, ReserveDefinition reserve, Modifiers modifiers) {
        double max = reserve.base() + reserves.bonus(reserve.id());
        for (Map.Entry<ResourceLocation, Double> mastery : reserve.perLevel().entrySet()) {
            max += mastery.getValue() * progress.mastery(definitions, mastery.getKey()).map(MasteryView::activeLevel).orElse(0);
        }
        return modifiers.apply(Stat.RESERVE_MAX, max, reserve.id());
    }

    // Saving and sending

    public CompoundTag save() {
        CompoundTag tag = progress.save();
        tag.putInt("version", VERSION);
        tag.put("nodes", nodes.save());
        tag.put("bars", bars.save());
        tag.put("reserves", reserves.save());
        tag.put("timers", timers.save());
        return tag;
    }

    public void load(CompoundTag tag) {
        progress.load(tag);
        nodes.load(tag.getCompound("nodes"));
        bars.load(tag.getCompound("bars"));
        reserves.load(tag.getCompound("reserves"));
        timers.load(tag.getCompound("timers"));
    }

    /** What the player became: paths, levels, nodes and the bar. */
    public CompoundTag saveGrowth() {
        CompoundTag tag = progress.saveForClient();
        tag.put("nodes", nodes.save());
        tag.put("bars", bars.save());
        return tag;
    }

    public void loadGrowth(CompoundTag tag) {
        progress.load(tag);
        nodes.load(tag.getCompound("nodes"));
        bars.load(tag.getCompound("bars"));
    }

    public boolean takeGrowthChanged() {
        return progress.takeChanged() | nodes.takeChanged() | bars.takeChanged();
    }

    /** What changes all the time, apart from the rest so that the message is small. */
    public CompoundTag saveStatus() {
        CompoundTag tag = new CompoundTag();
        tag.put("reserves", reserves.save());
        tag.put("timers", timers.saveForClient());
        tag.put("powers", powers.saveForClient());
        return tag;
    }

    public void loadStatus(CompoundTag tag) {
        reserves.load(tag.getCompound("reserves"));
        timers.load(tag.getCompound("timers"));
        powers.loadForClient(Tags.ids(tag, "powers"));
    }

    public boolean takeStatusChanged() {
        return reserves.takeChanged() | timers.takeChanged() | powers.takeChanged();
    }

    /** Whether the client must hear about these. */
    public boolean takeModifiersChanged(Modifiers now) {
        if (now.equals(sentModifiers)) {
            return false;
        }
        sentModifiers = now;
        return true;
    }

    /** The client starts from nothing: it must hear everything again. */
    public void markChanged() {
        progress.markChanged();
        nodes.markChanged();
        bars.markChanged();
        powers.markChanged();
        reserves.markChanged();
        timers.markChanged();
        sentModifiers = null;
    }
}
