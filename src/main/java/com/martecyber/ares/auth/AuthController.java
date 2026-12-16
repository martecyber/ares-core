package com.martecyber.ares.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.auth.dto.LoginRequest;
import com.martecyber.ares.auth.dto.LoginResponse;
import com.martecyber.ares.auth.dto.LogoutRequest;
import com.martecyber.ares.auth.dto.RefreshRequest;
import com.martecyber.ares.auth.dto.UserDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @Operation(summary = "Login (auth)", operationId = "loginAuth")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req.email(), req.password(), req.totp());
    }

    @Operation(summary = "Refresh (auth)", operationId = "refreshAuth")
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest req) {
        return auth.refresh(req.refreshToken());
    }

    @Operation(summary = "Logout (auth)", operationId = "logoutAuth")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody(required = false) LogoutRequest req) {
        if (req != null) auth.logout(req.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Me (auth)", operationId = "meAuth")
    @GetMapping("/me")
    public ResponseEntity<UserDto> me() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || a.getPrincipal() == null || "anonymousUser".equals(a.getPrincipal())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        Long userId = Long.parseLong(a.getName());
        return ResponseEntity.ok(auth.loadCurrent(userId));
    }

    @ExceptionHandler(AuthService.MfaRequiredException.class)
    public ProblemDetail handleMfaRequired() {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
            "A TOTP code is required to complete login.");
        pd.setTitle("MFA required");
        pd.setProperty("code", "mfa_required");
        return pd;
    }
}
