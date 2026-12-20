package com.martecyber.ares.setup;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Everything the first-run wizard collects, applied atomically by {@link SetupService#complete}. */
public record SetupRequest(
    @NotBlank String bootstrapToken,
    @NotNull @Valid Admin admin,
    @NotBlank String timezone,
    /** Optional absolute http(s) URL; blank leaves the public URL unset. */
    String publicUrl,
    /** Optional first customer organization. */
    @Valid Organization organization
) {
    public record Organization(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Pattern(regexp = "^(?!new$)(?![0-9]+$)[a-z0-9][a-z0-9-]{1,62}$",
            message = "slug must be lowercase alphanumeric + hyphens, 2-63 chars, not only digits, not 'new'")
        String slug
    ) {}

    public record Admin(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 120) String displayName,
        @NotBlank @Size(min = 12, max = 128) String password
    ) {}
}
