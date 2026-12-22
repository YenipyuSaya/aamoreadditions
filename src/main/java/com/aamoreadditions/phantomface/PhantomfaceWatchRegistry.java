package com.aamoreadditions.phantomface;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Watch index for Universal Phantomfaces: target dimension -> bound position -> watching faces.
 * A face is refreshed when its bound position, or one of that position's six neighbours, fires a
 * neighbour notification in the target dimension. Faces are kept by identity.
 */
public final class PhantomfaceWatchRegistry<T> {
    private record Key(ResourceKey<Level> dim, BlockPos pos) {}

    private final Map<Key, Set<T>> watchers = new HashMap<>();
    private final Map<T, Key> watched = new IdentityHashMap<>();

    /** Makes {@code face} watch {@code pos} in {@code dim}; moves it if it watched something else. */
    public synchronized void watch(T face, ResourceKey<Level> dim, BlockPos pos) {
        if (face == null || dim == null || pos == null) return;
        Key key = new Key(dim, pos.immutable());
        Key old = watched.get(face);
        if (key.equals(old)) return;
        unwatch(face);
        watchers.computeIfAbsent(key, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(face);
        watched.put(face, key);
    }

    public synchronized void unwatch(T face) {
        Key old = watched.remove(face);
        if (old == null) return;
        Set<T> set = watchers.get(old);
        if (set != null) {
            set.remove(face);
            if (set.isEmpty()) watchers.remove(old);
        }
    }

    /** Faces whose watched position is {@code changed} or directly adjacent to it, in {@code dim}. */
    public synchronized List<T> affected(ResourceKey<Level> dim, BlockPos changed) {
        List<T> out = new ArrayList<>();
        collect(out, dim, changed);
        for (Direction d : Direction.values()) collect(out, dim, changed.relative(d));
        return out;
    }

    private void collect(List<T> out, ResourceKey<Level> dim, BlockPos pos) {
        Set<T> set = watchers.get(new Key(dim, pos));
        if (set != null) out.addAll(set);
    }

    /** Drops every watch on positions in {@code dim} (level unloaded). */
    public synchronized void clearDimension(ResourceKey<Level> dim) {
        watchers.keySet().removeIf(k -> k.dim().equals(dim));
        watched.values().removeIf(k -> k.dim().equals(dim));
    }

    public synchronized boolean isWatching(T face) {
        return watched.containsKey(face);
    }

    public synchronized int watchedPositions() {
        return watchers.size();
    }
}
