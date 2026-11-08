package backend.dto;

/**
 * Result of login / refresh.
 *
 * @param accessToken  short-lived JWT; send as {@code Authorization: Bearer <token>}
 * @param tokenType    always "Bearer"
 * @param expiresIn    access-token lifetime in seconds
 * @param refreshToken long-lived opaque token, single use (rotated on every refresh)
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken) {

    @Override
    public String toString() {
        return "TokenResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + ", tokens=***]";
    }
}
