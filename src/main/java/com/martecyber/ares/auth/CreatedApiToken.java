package com.martecyber.ares.auth;

import com.martecyber.ares.auth.dto.ApiTokenDto;

/** A new token; its value is only shown here. */
public record CreatedApiToken(String token, ApiTokenDto metadata) {}
