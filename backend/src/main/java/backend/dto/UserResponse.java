package backend.dto;

import backend.model.Role;
import backend.model.User;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Public view of a user. Never includes the password hash or lockout state.
 */
public record UserResponse(UUID id, String email, String fullName, Set<Role> roles, Instant createdAt) {

    /** Maps a domain user to its API representation. */
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getRoles(), u.getCreatedAt());
    }
}
