package com.tmobile.inventory.security;

import com.tmobile.inventory.config.JwtProperties;
import com.tmobile.inventory.security.dto.AuthResponse;
import com.tmobile.inventory.security.dto.LoginRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public AuthResponse login(LoginRequest request) {
        var authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );
        var principal = (UserDetails) authentication.getPrincipal();
        var token = jwtService.generateToken(principal);
        var roles = principal.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .toList();
        return new AuthResponse(
            token,
            "Bearer",
            Instant.now().plus(jwtProperties.expiration()),
            principal.getUsername(),
            roles
        );
    }
}
