package com.tomato.security;

import java.util.UUID;

public record AuthenticatedUser(String userId, String actorId, String role) {
    public UUID getUserUuid() {
        return UUID.fromString(userId);
    }

    public UUID getActorUuid() {
        return actorId != null ? UUID.fromString(actorId) : null;
    }
}
