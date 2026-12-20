package com.martecyber.ares.setup;

import com.martecyber.ares.auth.dto.LoginResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public first-run endpoints (see SecurityConfig). Every write is gated by the bootstrap token
 * printed in the server log and refuses with 409 once setup has completed. Internal: not part of
 * the published API.
 */
@Tag(name = "Setup")
@RestController
@RequestMapping("/api/v1/setup")
public class SetupController {

    private final SetupService setup;

    public SetupController(SetupService setup) {
        this.setup = setup;
    }

    @Operation(summary = "Get setup status", operationId = "getSetupStatus")
    @GetMapping("/status")
    public SetupStatusResponse status(HttpServletRequest req) {
        return setup.status(req);
    }

    @Operation(summary = "Verify the bootstrap token (setup)", operationId = "verifySetupToken")
    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody SetupTokenRequest body) {
        setup.verifyToken(body.bootstrapToken());
    }

    @Operation(summary = "Complete the first-run setup", operationId = "completeSetup")
    @PostMapping("/complete")
    public LoginResponse complete(@Valid @RequestBody SetupRequest body) {
        return setup.complete(body);
    }
}
