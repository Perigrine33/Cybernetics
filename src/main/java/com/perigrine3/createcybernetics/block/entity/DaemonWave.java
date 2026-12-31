package com.perigrine3.createcybernetics.block.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// Track successful spawns, including members whose chunks are currently unloaded.
final class DaemonWave {
    private final Set<UUID> members = new HashSet<>();

    boolean ready() {
        return members.isEmpty();
    }

    UUID singleMember() {
        return members.size() == 1 ? members.iterator().next() : null;
    }

    void add(UUID id) {
        members.add(id);
    }

    boolean finishMember(UUID id) {
        return members.remove(id);
    }

    void save(CompoundTag tag) {
        if (!members.isEmpty()) {
            ListTag ids = new ListTag();
            for (UUID id : members) {
                ids.add(NbtUtils.createUUID(id));
            }
            tag.put("WaveMembers", ids);
        }
    }

    void load(CompoundTag tag) {
        members.clear();
        for (Tag id : tag.getList("WaveMembers", Tag.TAG_INT_ARRAY)) {
            members.add(NbtUtils.loadUUID(id));
        }
    }
}
