package backend.controller;

import backend.dto.UserResponse;
import backend.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Administrator-only endpoints. Protected twice: the URL rule in {@code SecurityConfig}
 * and {@code @PreAuthorize} here (defence in depth, so moving a route cannot silently expose it).
 */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin", description = "Administrator operations")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final UserService userService;

    public AdminController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/users")
    @Operation(summary = "List all users")
    @ApiResponse(responseCode = "200", description = "Users returned")
    @ApiResponse(responseCode = "403", description = "Caller is not an administrator")
    public List<UserResponse> listUsers() {
        return userService.listUsers();
    }
}
