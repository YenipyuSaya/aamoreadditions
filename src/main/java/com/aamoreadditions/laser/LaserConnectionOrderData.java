package com.aamoreadditions.laser;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-dimension saved establishment order of laser-relay connections.
 * Stored in the dimension's own data storage ({@code <dim>/data/aamoreadditions_laser_connection_order.dat}),
 * so it follows the world save, survives restarts, and coordinates in different dimensions never collide.
 * Not keyed by player.
 */
public final class LaserConnectionOrderData extends SavedData {
    public static final String NAME = "aamoreadditions_laser_connection_order";

    private final Map<String, Long> order = new HashMap<>();
    private long nextSeq = 1L;

    public LaserConnectionOrderData() {
        super();
    }

    public static LaserConnectionOrderData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(LaserConnectionOrderData::new, LaserConnectionOrderData::load), NAME);
    }

    public static LaserConnectionOrderData load(CompoundTag tag, HolderLookup.Provider provider) {
        LaserConnectionOrderData data = new LaserConnectionOrderData();
        ListTag list = tag.getList("Order", CompoundTag.TAG_COMPOUND);
        long max = 0L;
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            String key = entry.getString("Key");
            long seq = entry.getLong("Seq");
            if (key.isEmpty() || seq <= 0L) continue;
            data.order.put(key, seq);
            max = Math.max(max, seq);
        }
        data.nextSeq = Math.max(Math.max(1L, tag.getLong("NextSeq")), max + 1L);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (Map.Entry<String, Long> e : order.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Key", e.getKey());
            entry.putLong("Seq", e.getValue());
            list.add(entry);
        }
        tag.put("Order", list);
        tag.putLong("NextSeq", nextSeq);
        return tag;
    }

    /** 0 when the connection has no recorded order (e.g. made before this mod tracked order). */
    public long sequence(String key) {
        return order.getOrDefault(key, 0L);
    }

    public boolean contains(String key) {
        return order.containsKey(key);
    }

    /** Records the connection only if it has no order yet (network rebuilds must not reset order). */
    public boolean recordIfAbsent(String key) {
        if (order.containsKey(key)) return false;
        order.put(key, nextSeq++);
        setDirty();
        return true;
    }

    public boolean forget(String key) {
        if (order.remove(key) == null) return false;
        setDirty();
        return true;
    }

    public long nextSeq() {
        return nextSeq;
    }

    public int size() {
        return order.size();
    }
}
