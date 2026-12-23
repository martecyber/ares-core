package com.martecyber.ares.plugins;

import java.io.File;

/** Published once a plugin's beans are registered, so core can pick up what else its JAR carries. */
public record PluginLoadedEvent(String pluginId, File jar) {}
