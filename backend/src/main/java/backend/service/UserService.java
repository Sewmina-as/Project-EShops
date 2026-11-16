package backend.service;

import backend.dto.UserResponse;
import backend.exception.BadRequestException;
import backend.exception.ConflictException;
import backend.exception.ResourceNotFoundException;
import backend.model.Role;
import backend.model.User;
import backend.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * User account operations: creation (with password hashing), lookup, listing.
 * Roles are always supplied by trusted server code, never by request payloads.
 */
@Service
public class UserService {

    /** BCrypt only considers the first 72 bytes of a password. */
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** Trims and lower-cases an email so lookups and uniqueness are case-insensitive. */
    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Creates and stores a new user.
     *
     * @throws ConflictException   if the email is already registered
     * @throws BadRequestException if the password exceeds BCrypt's byte limit
     */
    public User createUser(String email, String rawPassword, String fullName, Set<Role> roles) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most 72 bytes long.");
        }
        User user = new User(UUID.randomUUID(), normalizeEmail(email), fullName.trim(),
                passwordEncoder.encode(rawPassword), roles, clock.instant());
        if (!userRepository.addIfEmailAbsent(user)) {
            throw new ConflictException("An account with this email already exists.");
        }
        return user;
    }

    /**
     * Replaces a user's password (hashes it and stores the user).
     *
     * @throws BadRequestException if the password exceeds BCrypt's byte limit
     */
    public void setPassword(User user, String rawPassword) {
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new BadRequestException("Password must be at most 72 bytes long.");
        }
        String hash = passwordEncoder.encode(rawPassword);
        user.setPasswordHash(hash);
        user.resetFailedLogins();
        userRepository.updatePassword(user.getId(), hash);
        userRepository.save(user);
    }

    /**
     * Invalidates all access tokens of the user immediately (they carry the old token version). Combine with
     * revoking the refresh tokens to end every session.
     */
    public void revokeAccessTokens(User user) {
        user.bumpTokenVersion();
        userRepository.incrementTokenVersion(user.getId());
    }

    /** Grants a role and stores the user. */
    public void addRole(User user, Role role) {
        user.addRole(role);
        userRepository.updateRoles(user.getId(), user.getRoles());
    }

    /** Removes a role and stores the user. */
    public void removeRole(User user, Role role) {
        user.removeRole(role);
        userRepository.updateRoles(user.getId(), user.getRoles());
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(normalizeEmail(email));
    }

    public Optional<User> findById(UUID id) {
        return userRepository.findById(id);
    }

    /** @throws ResourceNotFoundException if no such user */
    public User getById(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    public void save(User user) {
        userRepository.save(user);
    }

    public List<UserResponse> listUsers() {
        return userRepository.findAll().stream().map(UserResponse::from).toList();
    }
}
