package com.martecyber.ares.common;

/** Versions of the platform components. */
public record VersionsResponse(String api, String cli, String agent, String timezone) {}
