package org.example.systemmanagement.web;

import jakarta.validation.Valid;
import org.example.systemmanagement.service.UserAdminService;
import org.example.systemmanagement.web.dto.CreateUserRequest;
import org.example.systemmanagement.web.dto.UserSummaryResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public List<UserSummaryResponse> list() {
        return userAdminService.listUsers();
    }

    @GetMapping("/managers")
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public List<UserSummaryResponse> managers() {
        return userAdminService.listManagers();
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('HR', 'ADMIN')")
    public UserSummaryResponse register(@Valid @RequestBody CreateUserRequest request) {
        return userAdminService.register(request);
    }
}
