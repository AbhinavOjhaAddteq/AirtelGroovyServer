package com.airtel.groovyrunner.controller;

import com.airtel.groovyrunner.dto.LoginRequest;
import com.airtel.groovyrunner.dto.LoginResponse;
import com.airtel.groovyrunner.service.AuthService;
import com.airtel.groovyrunner.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest loginRequest) {
        if (authService.authenticate(loginRequest.getUsername(), loginRequest.getPassword())) {
            String token = jwtService.generateToken(loginRequest.getUsername());
            return ResponseEntity.ok(new LoginResponse(token, "Login successful"));
        } else {
            return ResponseEntity.badRequest()
                    .body(new LoginResponse(null, "Invalid credentials"));
        }
    }
}