package com.martecyber.ares.workflows;

/** Secret used to sign outbound calls of a node. */
public record WebhookSecretRequest(String secret) {}
