package com.martecyber.ares.agents;

/** Which agent packages this server can build. */
public record AgentFormatsResponse(boolean py, boolean zip, boolean deb, boolean rpm, boolean exe) {}
