package com.example.jwtauthlab.api;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.jwtauthlab.auth.dto.MeResponse;

@RestController
public class DemoApiController {

    @GetMapping("/api/public/health")
    public Message health() {
        return new Message("public", "No token required. Use this to confirm the app is up.");
    }

    @GetMapping("/api/me")
    public MeResponse me(Authentication authentication) {
        String role = authentication.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");
        return new MeResponse(authentication.getName(), role);
    }

    @GetMapping("/api/admin/stats")
    public Message adminStats() {
        return new Message("admin", "Only ROLE_ADMIN can see this. Try with alice (USER) vs admin (ADMIN).");
    }

    public record Message(String scope, String detail) {
    }
}
