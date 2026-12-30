package com.perigrine3.createcybernetics.expansion.clone;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Structured outcome returned by {@link CloneTransferService#transferToBody}.
 */
public record CloneTransferResult(
        Status status,
        @Nullable UUID previousBodyId,
        @Nullable UUID targetBodyId,
        String message
) {

    public enum Status {
        SUCCESS,
        INVALID_PLAYER,
        TARGET_NOT_FOUND,
        TARGET_NOT_READY,
        DIMENSION_UNAVAILABLE,
        CAPSULE_MISSING,
        TRANSFER_FAILED
    }

    public boolean isSuccess() {
        return this.status == Status.SUCCESS;
    }

    public static CloneTransferResult success(UUID previousBodyId, UUID targetBodyId) {
        return new CloneTransferResult(Status.SUCCESS, previousBodyId, targetBodyId, "Consciousness transferred");
    }

    public static CloneTransferResult failure(Status status, @Nullable UUID targetBodyId, String message) {
        return new CloneTransferResult(status, null, targetBodyId, message == null ? status.name() : message);
    }
}
