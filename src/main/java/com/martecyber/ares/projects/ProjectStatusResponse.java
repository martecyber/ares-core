package com.martecyber.ares.projects;

/** What the API returns for a ProjectStatus. */
public record ProjectStatusResponse(
    Long id,
    String name,
    String description,
    boolean meansClosed
) {
    public static ProjectStatusResponse of(ProjectStatus e) {
        return e == null ? null : new ProjectStatusResponse(
            e.getId(),
            e.getName(),
            e.getDescription(),
            e.isMeansClosed());
    }
}
