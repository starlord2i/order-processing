package com.example.jwtauthlab.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.jwtauthlab.auth.dto.LoginRequest;
import com.example.jwtauthlab.auth.dto.RegisterRequest;
import com.example.jwtauthlab.auth.dto.TokenResponse;
import com.example.jwtauthlab.jwt.JwtProperties;
import com.example.jwtauthlab.jwt.JwtService;
import com.example.jwtauthlab.user.RefreshToken;
import com.example.jwtauthlab.user.RefreshTokenRepository;
import com.example.jwtauthlab.user.Role;
import com.example.jwtauthlab.user.UserAccount;
import com.example.jwtauthlab.user.UserRepository;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            JwtProperties jwtProperties
    ) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public TokenResponse register(RegisterRequest request) {
        if (users.existsByUsername(request.username())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already taken");
        }
        UserAccount user = users.save(new UserAccount(
                request.username(),
                passwordEncoder.encode(request.password()),
                Role.USER
        ));
        return issueTokens(user);
    }

    /**
     * AuthenticationManager checks username + BCrypt password via UserDetailsService.
     * Only after that succeeds do we mint tokens. Wrong password never produces a JWT.
     */
    @Transactional
    public TokenResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );
        UserAccount user = users.findByUsername(request.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bad credentials"));
        return issueTokens(user);
    }

    /**
     * Rotation: old refresh token is revoked, a new pair is issued.
     * Reusing a revoked refresh token is treated as theft and all of that user's sessions are revoked.
     */
    @Transactional
    public TokenResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(hash(rawRefreshToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown refresh token"));

        if (stored.isRevoked()) {
            if ("ROTATED".equals(stored.getRevokedReason())) {
                refreshTokens.findByUserAndRevokedFalse(stored.getUser())
                        .forEach(token -> token.revoke("REUSE"));
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Refresh token reuse detected; sessions revoked"
                );
            }
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token already revoked");
        }
        if (!stored.isUsable(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired");
        }

        stored.revoke("ROTATED");
        return issueTokens(stored.getUser());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokens.findByTokenHash(hash(rawRefreshToken)).ifPresent(token -> token.revoke("LOGOUT"));
    }

    private TokenResponse issueTokens(UserAccount user) {
        String access = jwtService.createAccessToken(user);
        String refresh = randomToken();
        refreshTokens.save(new RefreshToken(
                hash(refresh),
                user,
                Instant.now().plus(jwtProperties.getRefreshTokenTtl())
        ));
        return new TokenResponse(
                access,
                refresh,
                "Bearer",
                jwtProperties.getAccessTokenTtl().toSeconds(),
                user.getUsername(),
                user.getRole().name()
        );
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
