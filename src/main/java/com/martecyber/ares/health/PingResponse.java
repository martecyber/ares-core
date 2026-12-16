package com.martecyber.ares.health;

/** The server is up. */
public record PingResponse(String status, String service, String time) {}
