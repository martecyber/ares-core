package com.martecyber.ares.plugins;

/**
 * Thrown by {@link PluginService#install} when a plugin's own {@link PluginManifest#dependsOn}
 * can't be satisfied, not even by installing, enabling or updating plugins from a repository. Carries structured {@code pluginId}/{@code dependencyId}/{@code disabled} fields (not
 * just a message string) so {@code GlobalExceptionHandler} can hand the frontend enough to show a
 * dedicated "can't install — missing dependency" modal instead of a generic error toast, the same
 * way {@link MissingPluginException} lets a missing-plugin 404 be told apart from an ordinary one.
 */
public class PluginDependencyException extends RuntimeException {

    private final String pluginId;
    private final String dependencyId;
    private final boolean disabled;

    private PluginDependencyException(String message, String pluginId, String dependencyId, boolean disabled) {
        super(message);
        this.pluginId = pluginId;
        this.dependencyId = dependencyId;
        this.disabled = disabled;
    }

    /** One or more dependencies can neither be found installed nor obtained from a repository.
     *  {@code dependencyId}/{@code disabled} describe the first of them; the message lists all. */
    public static PluginDependencyException unresolved(String pluginId, String dependencyId,
                                                        boolean disabled, java.util.List<String> problems) {
        return new PluginDependencyException(
            "Plugin '" + pluginId + "' cannot be installed. " + String.join(". ", problems),
            pluginId, dependencyId, disabled);
    }

    public String getPluginId() { return pluginId; }
    public String getDependencyId() { return dependencyId; }
    public boolean isDisabled() { return disabled; }
}
