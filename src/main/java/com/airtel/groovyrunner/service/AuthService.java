package com.airtel.groovyrunner.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class AuthService {
    
    // Simple hardcoded authentication - replace with your actual user service
    public boolean authenticate(String username, String password) {
        // For demo purposes - replace with actual authentication logic
        return "admin".equals(username) && "password".equals(password);
    }
}