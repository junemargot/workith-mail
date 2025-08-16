package com.workith.mail.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/test-auth")
public class TestAuthController {
    
    @GetMapping("/check")
    public Map<String, Object> checkAuth(@AuthenticationPrincipal UserDetails principal) {
        Map<String, Object> result = new HashMap<>();
        
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        
        result.put("authenticationPresent", auth != null);
        result.put("authenticationType", auth != null ? auth.getClass().getSimpleName() : null);
        result.put("isAuthenticated", auth != null && auth.isAuthenticated());
        result.put("principalFromAnnotation", principal != null);
        result.put("principalFromContext", auth != null ? auth.getPrincipal() : null);
        result.put("authorities", auth != null ? auth.getAuthorities() : null);
        
        if (principal != null) {
            result.put("username", principal.getUsername());
        }
        
        return result;
    }
}