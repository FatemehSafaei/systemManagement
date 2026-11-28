package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.domain.UserRole;
import org.example.systemmanagement.exception.ApiException;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.security.JwtService;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.web.dto.ConfirmResetPasswordRequest;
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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthService {

    private static final int DEFAULT_BALANCE = 26;

    private static final long RESET_TOKEN_HOURS = 2;

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;
    private final MailService mailService;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AppUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            NotificationService notificationService,
            MailService mailService
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
        this.mailService = mailService;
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

    private static final Set<String> ALLOWED_THEMES = Set.of(
            "frost", "dark", "pastel", "cream", "green", "ocean", "light"
    );
    private static final Set<String> ALLOWED_AVATARS = Set.of(
            "woman", "man", "fox", "cat", "panda", "bunny"
    );

    @Transactional
    public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        AppUser user = userRepository.findById(userId).orElseThrow();
        if (request.theme() != null && !request.theme().isBlank()) {
            String theme = request.theme().trim().toLowerCase();
            if ("light".equals(theme)) {
                theme = "frost";
            }
            if (!ALLOWED_THEMES.contains(theme)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid theme");
            }
            user.setTheme(theme);
        }
        if (request.avatarKey() != null && !request.avatarKey().isBlank()) {
            String key = request.avatarKey().trim().toLowerCase();
            if (!ALLOWED_AVATARS.contains(key)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid avatar");
            }
            user.setAvatarKey(key);
        }
        if (request.avatarColor() != null && !request.avatarColor().isBlank()) {
            String color = request.avatarColor().trim();
            if (color.length() > 16) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid avatar color");
            }
            user.setAvatarColor(color);
        }
        if (request.fullName() != null) {
            String fullName = request.fullName().trim();
            if (fullName.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Full name is required");
            }
            user.setFullName(fullName);
        }
        if (request.email() != null) {
            String email = blankToNull(request.email());
            if (email != null) {
                userRepository.findByEmailIgnoreCase(email)
                        .filter(other -> !other.getId().equals(userId))
                        .ifPresent(other -> {
                            throw new ApiException(HttpStatus.CONFLICT, "Email already exists");
                        });
            }
            user.setEmail(email);
        }
        if (request.nationalId() != null) {
            String nationalId = blankToNull(request.nationalId());
            if (nationalId != null) {
                userRepository.findByNationalId(nationalId)
                        .filter(other -> !other.getId().equals(userId))
                        .ifPresent(other -> {
                            throw new ApiException(HttpStatus.CONFLICT, "National ID already exists");
                        });
            }
            user.setNationalId(nationalId);
        }
        if (request.jobTitle() != null) {
            user.setJobTitle(blankToNull(request.jobTitle()));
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
        String nationalId = request.nationalId().trim();
        if (userRepository.existsByNationalId(nationalId)) {
            throw new ApiException(HttpStatus.CONFLICT, "National ID already exists");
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
        user.setNationalId(nationalId);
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

        // Always same outer status to avoid account enumeration; details only when match.
        Map<String, String> response = new LinkedHashMap<>();
        response.put("status", "ok");
        response.put("message", "اگر حسابی با این مشخصات باشد، لینک بازیابی برایتان ارسال می‌شود.");

        if (user == null || !user.isActive()) {
            return response;
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        user.setResetToken(token);
        user.setResetTokenExpires(Instant.now().plus(RESET_TOKEN_HOURS, ChronoUnit.HOURS));
        userRepository.save(user);

        String resetLink = mailService.buildResetLink(token);
        String hrMessage = "کاربر «" + user.getUsername() + "»"
                + (user.getFullName() != null ? " (" + user.getFullName() + ")" : "")
                + (user.getEmail() != null ? " — " + user.getEmail() : "")
                + " درخواست بازیابی رمز داده است.";
        userRepository.findByRole(UserRole.HR).stream()
                .filter(AppUser::isActive)
                .forEach(hr -> notificationService.notify(hr, "درخواست بازیابی رمز", hrMessage, null));
        userRepository.findByRole(UserRole.ADMIN).stream()
                .filter(AppUser::isActive)
                .forEach(admin -> notificationService.notify(admin, "درخواست بازیابی رمز", hrMessage, null));

        boolean mailed = false;
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            mailed = mailService.sendText(
                    user.getEmail().trim(),
                    "بازیابی رمز عبور — سامانه مرخصی",
                    "سلام " + user.getFullName() + "،\n\n"
                            + "برای تعیین رمز جدید روی لینک زیر کلیک کنید (اعتبار: "
                            + RESET_TOKEN_HOURS + " ساعت):\n"
                            + resetLink + "\n\n"
                            + "اگر این درخواست از سمت شما نبوده، این پیام را نادیده بگیرید.\n"
            );
        }

        if (mailed) {
            response.put("message", "لینک بازیابی رمز به ایمیل ثبت‌شده ارسال شد. صندوق ورودی و هرزنامه را چک کنید.");
            notificationService.notify(
                    user,
                    "لینک بازیابی ارسال شد",
                    "لینک تغییر رمز به ایمیل شما ارسال شد.",
                    null
            );
        } else if (user.getEmail() == null || user.getEmail().isBlank()) {
            response.put("message", "برای این حساب ایمیلی ثبت نشده. از HR بخواهید رمز را از مدیریت کاربران تغییر دهد.");
        } else if (mailService.exposeResetLinkWhenMailFails()) {
            // Local/dev fallback until SMTP is configured
            response.put("message", "ارسال ایمیل پیکربندی نشده؛ از این لینک برای تعیین رمز استفاده کنید (موقتی): " + resetLink);
            response.put("resetLink", resetLink);
            notificationService.notify(
                    user,
                    "لینک بازیابی رمز",
                    "ارسال ایمیل فعال نیست. لینک موقت: " + resetLink,
                    null
            );
        } else {
            response.put("message", "ارسال ایمیل فعلاً ممکن نیست. از HR بخواهید رمز را تغییر دهد.");
        }
        return response;
    }

    @Transactional
    public Map<String, String> confirmResetPassword(ConfirmResetPasswordRequest request) {
        String token = request.token().trim();
        AppUser user = userRepository.findByResetToken(token)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset token"));
        if (!user.isActive()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Account is not active");
        }
        if (user.getResetTokenExpires() == null || user.getResetTokenExpires().isBefore(Instant.now())) {
            user.setResetToken(null);
            user.setResetTokenExpires(null);
            userRepository.save(user);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset token");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setResetToken(null);
        user.setResetTokenExpires(null);
        userRepository.save(user);
        notificationService.notify(
                user,
                "رمز عبور تغییر کرد",
                "رمز عبور شما با موفقیت به‌روز شد. اکنون می‌توانید وارد شوید.",
                null
        );
        return Map.of("status", "ok", "message", "رمز عبور با موفقیت تغییر کرد. وارد شوید.");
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
                user.getJobTitle(),
                user.getNationalId(),
                safeTheme(user.getTheme()),
                safeAvatarKey(user.getAvatarKey()),
                safeAvatarColor(user.getAvatarColor())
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
                user.getJobTitle(),
                user.getEmail(),
                user.getNationalId(),
                safeTheme(user.getTheme()),
                safeAvatarKey(user.getAvatarKey()),
                safeAvatarColor(user.getAvatarColor())
        );
    }

    private static String safeTheme(String theme) {
        return theme == null || theme.isBlank() ? "frost" : theme.trim();
    }

    private static String safeAvatarKey(String key) {
        return key == null || key.isBlank() ? "woman" : key.trim();
    }

    private static String safeAvatarColor(String color) {
        return color == null || color.isBlank() ? "#f9a8d4" : color.trim();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
