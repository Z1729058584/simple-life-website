package com.example.memoryassistant.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.JWTVerifier;
import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.UserEntity;
import com.example.memoryassistant.model.AuthResponse;
import com.example.memoryassistant.model.UserOut;
import com.example.memoryassistant.repository.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final int expirationDays;
    private final String issuer;

    public AuthService(UserRepository userRepository, AppProperties properties) {
        this.userRepository = userRepository;
        this.algorithm = Algorithm.HMAC256(properties.getJwtSecret());
        this.issuer = properties.getAppName();
        this.verifier = JWT.require(algorithm).withIssuer(issuer).build();
        this.expirationDays = properties.getJwtExpirationDays();
    }

    @Transactional
    public AuthResponse register(String email, String password) {
        String normalizedEmail = normalizeEmail(email);
        validatePassword(password);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException("该邮箱已经注册");
        }
        UserEntity user = new UserEntity();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(password));
        return response(userRepository.save(user));
    }

    public AuthResponse login(String email, String password) {
        validatePassword(password);
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizeEmail(email))
            .orElseThrow(() -> new BadCredentialsException("邮箱或密码错误"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadCredentialsException("邮箱或密码错误");
        }
        return response(user);
    }

    public UserEntity requireUser(String userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("登录状态已失效"));
    }

    public void verifyCurrentPassword(String userId, String password) {
        if (password == null || password.length() < 8 || password.length() > 72) {
            throw new IllegalArgumentException("密码长度须为 8–72 个字符，且不超过 72 字节");
        }
        validatePassword(password);
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> new BadCredentialsException("账号验证失败"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BadCredentialsException("账号验证失败");
        }
    }

    public String verify(String token) {
        return verifier.verify(token).getSubject();
    }

    private AuthResponse response(UserEntity user) {
        Instant now = Instant.now();
        String token = JWT.create()
            .withIssuer(issuer)
            .withSubject(user.getId())
            .withIssuedAt(now)
            .withExpiresAt(now.plus(expirationDays, ChronoUnit.DAYS))
            .sign(algorithm);
        return new AuthResponse(token, UserOut.fromEntity(user));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private void validatePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("密码长度不能超过 72 个字节");
        }
    }
}
