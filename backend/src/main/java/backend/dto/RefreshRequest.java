package backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Carries a refresh token for {@code /auth/refresh} and {@code /auth/logout}.
 *
 * @param refreshToken the opaque refresh token previously issued by login or refresh
 */
public record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {

    @Override
    public String toString() {
        return "RefreshRequest[refreshToken=***]";
    }
}
