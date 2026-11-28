package org.example.systemmanagement.web;

import jakarta.validation.Valid;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.service.AuthService;
import org.example.systemmanagement.web.dto.ConfirmResetPasswordRequest;
import org.example.systemmanagement.web.dto.ForgotPasswordRequest;
import org.example.systemmanagement.web.dto.LoginRequest;
import org.example.systemmanagement.web.dto.LoginResponse;
import org.example.systemmanagement.web.dto.SelfRegisterRequest;
import org.example.systemmanagement.web.dto.UpdateProfileRequest;
import org.example.systemmanagement.web.dto.UserProfileResponse;
import org.example.systemmanagement.web.dto.UserSummaryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    public LoginResponse register(@Valid @RequestBody SelfRegisterRequest request) {
        return authService.selfRegister(request);
    }

    @PostMapping("/forgot-password")
    public Map<String, String> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return authService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody ConfirmResetPasswordRequest request) {
        return authService.confirmResetPassword(request);
    }

    @GetMapping("/managers")
    public List<UserSummaryResponse> managers() {
        return authService.listPublicManagers();
    }

    @GetMapping("/departments")
    public List<String> departments() {
        return authService.listPublicDepartments();
    }

    @GetMapping("/me")
    public UserProfileResponse me(@AuthenticationPrincipal UserPrincipal principal) {
        return authService.me(principal.getId());
    }

    @PatchMapping("/profile")
    public UserProfileResponse updateProfile(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return authService.updateProfile(principal.getId(), request);
    }
}
