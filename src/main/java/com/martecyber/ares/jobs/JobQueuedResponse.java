package com.martecyber.ares.jobs;

/** Work accepted and queued as a job. */
public record JobQueuedResponse(Long jobId, String status) {}
