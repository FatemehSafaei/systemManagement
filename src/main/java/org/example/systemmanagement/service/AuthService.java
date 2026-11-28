package org.example.systemmanagement.service;

import org.example.systemmanagement.domain.AppUser;
import org.example.systemmanagement.repository.AppUserRepository;
import org.example.systemmanagement.security.JwtService;
import org.example.systemmanagement.security.UserPrincipal;
import org.example.systemmanagement.web.dto.LoginRequest;
import org.example.systemmanagement.web.dto.LoginResponse;
import org.example.systemmanagement.web.dto.UserProfileResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AppUserRepository userRepository;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService, AppUserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        AppUser user = userRepository.findById(principal.getId()).orElseThrow();
        String token = jwtService.generateToken(principal);
        return new LoginResponse(token, "Bearer", user.getId(), user.getUsername(), user.getFullName(), user.getRole().name(), user.getAnnualBalance());
    }

    @Transactional(readOnly = true)
    public UserProfileResponse me(Long userId) {
        AppUser user = userRepository.findById(userId).orElseThrow();
        return new UserProfileResponse(user.getId(), user.getUsername(), user.getFullName(), user.getRole().name(), user.getAnnualBalance(), user.getDepartment(), user.getEmail());
    }
}
