package com.martecyber.ares.setup;

import jakarta.validation.constraints.NotBlank;

public record SetupTokenRequest(@NotBlank String bootstrapToken) {}
