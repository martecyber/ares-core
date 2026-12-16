package com.martecyber.ares.agents.tasks;

/** Targets a task definition would resolve to. */
public record TargetPreviewResponse(int count, java.util.List<String> items, java.util.List<String> sample) {}
