package backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Carries the token from an emailed confirmation or unsubscribe link. */
public record TokenRequest(@NotBlank @Size(max = 128) String token) {

    @Override
    public String toString() {
        return "TokenRequest[token=***]";
    }
}
