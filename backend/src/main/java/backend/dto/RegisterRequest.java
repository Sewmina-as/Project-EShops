package backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Public sign-up payload. There is deliberately no role field: new accounts are always CUSTOMER.
 * Password rules: 10-72 characters (72 is BCrypt's limit) with at least one letter and one digit.
 *
 * @param email    sign-in identifier
 * @param password plain-text password (never logged; see {@link #toString()})
 * @param fullName display name
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank
        @Size(min = 10, max = 72)
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "must contain at least one letter and one digit")
        String password,
        @NotBlank @Size(max = 100) String fullName) {

    /** Masks the password so accidental logging cannot leak it. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", password=***, fullName=" + fullName + "]";
    }
}
