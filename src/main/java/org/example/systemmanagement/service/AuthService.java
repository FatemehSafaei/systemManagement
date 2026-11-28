package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.security.JwtService;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.web.dto.ForgotPasswordRequest;
import org.example.systemmanagement.web.dto.LoginRequest;
import org.example.systemmanagement.web.dto.LoginResponse;
import org.example.systemmanagement.web.dto.SelfRegisterRequest;
import org.example.systemmanagement.web.dto.UpdateProfileRequest;
import org.example.systemmanagement.web.dto.UserProfileResponse;
import org.example.systemmanagement.web.dto.UserSummaryResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class AuthService {

    private static final int DEFAULT_BALANCE = 26;

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        AppUser user = userRepository.findById(principal.getId()).orElseThrow();
        return toLoginResponse(user, jwtService.generateToken(principal));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse me(Long userId) {
        return toProfile(userRepository.findById(userId).orElseThrow());
    }

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        AppUser user = userRepository.findById(userId).orElseThrow();
        if (request.theme() != null && !request.theme().isBlank()) {
            user.setTheme(request.theme().trim());
        }
        if (request.avatarKey() != null && !request.avatarKey().isBlank()) {
            user.setAvatarKey(request.avatarKey().trim());
        }
        if (request.avatarColor() != null && !request.avatarColor().isBlank()) {
            user.setAvatarColor(request.avatarColor().trim());
        }
        return toProfile(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listPublicManagers() {
        return userRepository.findByRole(UserRole.MANAGER).stream()
                .filter(AppUser::isActive)
                .map(UserSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<String> listPublicDepartments() {
        return userRepository.findAll().stream()
                .map(AppUser::getDepartment)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(d -> !d.isEmpty())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    @Transactional
    public LoginResponse selfRegister(SelfRegisterRequest request) {
        String username = request.username().trim();
        if (userRepository.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already exists");
        }
        if (request.email() != null && !request.email().isBlank()
                && userRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "Email already exists");
        }

        AppUser manager = userRepository.findById(request.managerId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Manager not found"));
        if (manager.getRole() != UserRole.MANAGER || !manager.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "managerId must reference an active MANAGER");
        }

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setEmail(blankToNull(request.email()));
        user.setDepartment(blankToNull(request.department()));
        user.setRole(UserRole.EMPLOYEE);
        user.setManager(manager);
        user.setAnnualBalance(DEFAULT_BALANCE);
        user.setActive(true);
        userRepository.save(user);

        notificationService.notify(
                manager,
                "New employee registered",
                user.getFullName() + " (" + user.getUsername() + ") joined your team",
                null
        );

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(username, request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        return toLoginResponse(user, jwtService.generateToken(principal));
    }

    @Transactional
    public Map<String, String> forgotPassword(ForgotPasswordRequest request) {
        String key = request.usernameOrEmail().trim();
        AppUser user = userRepository.findByUsername(key)
                .or(() -> userRepository.findByEmailIgnoreCase(key))
                .orElse(null);

        if (user != null && user.isActive()) {
            String message = "Password reset requested for " + user.getUsername()
                    + (user.getEmail() != null ? " (" + user.getEmail() + ")" : "");
            userRepository.findByRole(UserRole.HR).stream()
                    .filter(AppUser::isActive)
                    .forEach(hr -> notificationService.notify(hr, "Password reset request", message, null));
            userRepository.findByRole(UserRole.ADMIN).stream()
                    .filter(AppUser::isActive)
                    .forEach(admin -> notificationService.notify(admin, "Password reset request", message, null));
            notificationService.notify(
                    user,
                    "Password reset received",
                    "Your reset request was sent to HR/Admin. They will contact you shortly.",
                    null
            );
        }

        return Map.of(
                "status", "ok",
                "message", "If an account matches, HR/Admin has been notified"
        );
    }

    private LoginResponse toLoginResponse(AppUser user, String token) {
        return new LoginResponse(
                token,
                "Bearer",
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole().name(),
                user.getAnnualBalance(),
                user.getEmail(),
                user.getDepartment(),
                user.getTheme(),
                user.getAvatarKey(),
                user.getAvatarColor()
        );
    }

    private UserProfileResponse toProfile(AppUser user) {
        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole().name(),
                user.getAnnualBalance(),
                user.getDepartment(),
                user.getEmail(),
                user.getTheme(),
                user.getAvatarKey(),
                user.getAvatarColor()
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
