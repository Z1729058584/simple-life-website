package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.AuthRequest;
import com.example.memoryassistant.model.AuthResponse;
import com.example.memoryassistant.model.UserOut;
import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody AuthRequest request) {
        return authService.register(request.email(), request.password());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request) {
        return authService.login(request.email(), request.password());
    }

    @GetMapping("/me")
    public UserOut me() {
        return UserOut.fromEntity(authService.requireUser(CurrentUser.id()));
    }
}
