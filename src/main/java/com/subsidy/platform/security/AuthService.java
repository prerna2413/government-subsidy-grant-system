package com.subsidy.platform.security;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class AuthService {

    private static final long TOKEN_HOURS = 8;

    private record UserRow(Long id, String username, String passwordHash, String fullName,
                           Long districtId, boolean active) {
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    public AuthService(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        List<UserRow> users = jdbc.query(
                "SELECT id, username, password_hash, full_name, district_id, active FROM app_user WHERE username = ?",
                (rs, i) -> new UserRow(rs.getLong("id"), rs.getString("username"),
                        rs.getString("password_hash"), rs.getString("full_name"),
                        rs.getObject("district_id", Long.class), rs.getBoolean("active")),
                request.username().trim());

        // Same message for "no such user" and "wrong password", so usernames cannot be guessed
        if (users.isEmpty() || !users.get(0).active()
                || !passwordEncoder.matches(request.password(), users.get(0).passwordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        UserRow user = users.get(0);

        List<String> roles = jdbc.queryForList(
                "SELECT r.code FROM user_role ur JOIN app_role r ON r.id = ur.role_id WHERE ur.user_id = ?",
                String.class, user.id());

        Instant now = Instant.now();
        Instant expiresAt = now.plus(TOKEN_HOURS, ChronoUnit.HOURS);

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("subsidy-platform")
                .subject(user.username())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("uid", user.id())
                .claim("name", user.fullName())
                .claim("roles", roles);
        if (user.districtId() != null) {
            claims.claim("districtId", user.districtId());
        }

        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();

        return new LoginResponse(token, "Bearer", expiresAt, user.id(), user.username(),
                user.fullName(), user.districtId(), roles);
    }
}