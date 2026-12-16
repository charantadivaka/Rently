package com.rently.service;

import com.rently.dto.auth.*;
import com.rently.exception.BusinessException;
import com.rently.exception.UnauthorizedException;
import com.rently.model.User;
import com.rently.model.enums.UserRole;
import com.rently.repository.UserRepository;
import com.rently.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authManager;
    private final JwtTokenProvider tokenProvider;
    private final TokenRevocationService tokenRevocationService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.getEmail())) {
            throw new BusinessException("Email already registered: " + req.getEmail());
        }
        if (userRepository.existsByPhone(req.getPhone())) {
            throw new BusinessException("Phone already registered: " + req.getPhone());
        }

        String requestedRole = req.getRole() != null ? req.getRole().toUpperCase() : "RENTER";
        if (!"RENTER".equals(requestedRole) && !"OWNER".equals(requestedRole) && !"BOTH".equals(requestedRole)) {
            throw new BusinessException("Invalid role provided");
        }

        User user = User.builder()
                .name(req.getName())
                .email(req.getEmail())
                .phone(req.getPhone())
                .passwordHash(passwordEncoder.encode(req.getPassword()))
                .role(UserRole.valueOf(requestedRole))
                .build();

        User saved = userRepository.save(user);
        log.info("New user registered: {} ({})", saved.getEmail(), saved.getRole());

        String accessToken = tokenProvider.generateAccessTokenFromEmail(saved.getEmail());
        String refreshToken = tokenProvider.generateRefreshToken(saved.getEmail());
        tokenRevocationService.registerRefreshToken(
                saved.getId(), tokenProvider.extractJti(refreshToken), tokenProvider.getRefreshTokenExpiry());

        return buildAuthResponse(saved, accessToken, refreshToken);
    }

    public AuthResponse login(LoginRequest req) {
        Authentication auth = authManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword()));

        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new BusinessException("User not found"));

        String accessToken = tokenProvider.generateAccessToken(auth);
        String refreshToken = tokenProvider.generateRefreshToken(req.getEmail());
        tokenRevocationService.registerRefreshToken(
                user.getId(), tokenProvider.extractJti(refreshToken), tokenProvider.getRefreshTokenExpiry());

        return buildAuthResponse(user, accessToken, refreshToken);
    }

    public AuthResponse refresh(RefreshTokenRequest req) {
        String token = req.getRefreshToken();
        if (!tokenProvider.validateRefreshToken(token)) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }
        
        String email = tokenProvider.extractEmail(token);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));

        if (!user.isActive()) {
            throw new UnauthorizedException("User account is disabled");
        }

        String presentedJti = tokenProvider.extractJti(token);
        tokenRevocationService.consumeRefreshTokenOrDetectReuse(
                user.getId(), presentedJti, tokenProvider.getRefreshTokenExpiry());

        String newAccessToken = tokenProvider.generateAccessTokenFromEmail(email);
        String newRefreshToken = tokenProvider.generateRefreshToken(email);
        tokenRevocationService.registerRefreshToken(
                user.getId(), tokenProvider.extractJti(newRefreshToken), tokenProvider.getRefreshTokenExpiry());
        
        return buildAuthResponse(user, newAccessToken, newRefreshToken);
    }

    public void logout(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank() && tokenProvider.validateAccessToken(accessToken)) {
            long remainingMs = tokenProvider.extractExpiration(accessToken).getTime() - System.currentTimeMillis();
            tokenRevocationService.revokeAccessToken(tokenProvider.extractJti(accessToken), remainingMs);
        }
        if (refreshToken != null && !refreshToken.isBlank() && tokenProvider.validateRefreshToken(refreshToken)) {
            String email = tokenProvider.extractEmail(refreshToken);
            Long userId = userRepository.findByEmail(email).map(User::getId).orElse(null);
            tokenRevocationService.revokeRefreshToken(userId, tokenProvider.extractJti(refreshToken));
        }
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(tokenProvider.getAccessTokenExpiry())
                .user(AuthResponse.UserDto.builder()
                        .id(user.getId())
                        .name(user.getName())
                        .email(user.getEmail())
                        .role(user.getRole().name())
                        .profilePicUrl(user.getProfilePicUrl())
                        .aadhaarVerified(user.isAadhaarVerified())
                        .dlVerified(user.isDlVerified())
                        .build())
                .build();
    }

    public UserProfileDto getCurrentUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("User not found"));
        return UserProfileDto.fromEntity(user);
    }
}
