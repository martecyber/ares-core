package com.martecyber.ares.health;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Controller for ping endpoint to check the health of the server
 */
@Tag(name = "Platform")
@RestController
@RequestMapping("/api/v1")
public class PingController {

	/**
	 * GET Mapping for /ping endpoint
	 * @return a Map object telling the status, service name and current time.
	 */
    @Operation(summary = "Ping (ping)", operationId = "pingPing")
    @GetMapping("/ping")
    public PingResponse ping() {
        return new PingResponse("ok", "ares-core", Instant.now().toString());
    }
}
