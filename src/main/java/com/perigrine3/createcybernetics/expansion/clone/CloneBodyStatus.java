package com.perigrine3.createcybernetics.expansion.clone;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Lifecycle state of a registered clone body in {@link CloneRegistrySavedData}.
 */
public enum CloneBodyStatus {
    GROWING,
    READY,
    ACTIVE,
    DESTROYED;

    public boolean isTransferable() {
        return this == READY;
    }

    public String serializedName() {
        return name();
    }

    public static CloneBodyStatus fromName(@Nullable String raw, CloneBodyStatus fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (CloneBodyStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        return fallback;
    }
}
