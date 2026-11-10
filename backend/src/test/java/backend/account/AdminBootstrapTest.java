package backend.account;

import backend.config.AdminBootstrap;
import backend.config.AppProperties;
import backend.dto.UserResponse;
import backend.model.Role;
import backend.service.UserService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests of the first-admin bootstrap rules. */
class AdminBootstrapTest {

    private final UserService userService = mock(UserService.class);
    private final AdminBootstrap bootstrap = new AdminBootstrap(userService, mock(AppProperties.class));

    private static UserResponse user(Set<Role> roles) {
        return new UserResponse(UUID.randomUUID(), "x@example.com", "X", roles, Instant.now());
    }

    @Test
    void createsTheFirstAdminWhenNoneExists() {
        when(userService.listUsers()).thenReturn(List.of(user(Set.of(Role.CUSTOMER))));

        bootstrap.bootstrap("boss@example.com", "Bootstrap-Pass-123");

        verify(userService).createUser(eq("boss@example.com"), eq("Bootstrap-Pass-123"), any(),
                eq(Set.of(Role.ADMIN, Role.CUSTOMER)));
    }

    @Test
    void doesNothingWhenAnAdminAlreadyExists() {
        when(userService.listUsers()).thenReturn(List.of(user(Set.of(Role.ADMIN))));

        bootstrap.bootstrap("boss@example.com", "Bootstrap-Pass-123");

        verify(userService, never()).createUser(any(), any(), any(), any());
    }

    @Test
    void isSwitchedOffWhenNothingIsConfigured() {
        bootstrap.bootstrap("", "");
        bootstrap.bootstrap(null, null);

        verify(userService, never()).createUser(any(), any(), any(), any());
    }

    @Test
    void refusesHalfConfiguredOrWeakSetups() {
        assertThatThrownBy(() -> bootstrap.bootstrap("boss@example.com", ""))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> bootstrap.bootstrap("", "Bootstrap-Pass-123"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> bootstrap.bootstrap("boss@example.com", "short"))
                .isInstanceOf(IllegalStateException.class);
    }
}
