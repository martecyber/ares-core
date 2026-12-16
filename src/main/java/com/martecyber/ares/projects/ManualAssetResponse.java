package com.martecyber.ares.projects;

/** The asset added to the project, and whether it is new. */
public record ManualAssetResponse(Long id, String code, String type, String identifier, boolean created) {}
