package com.martecyber.ares.kb.wordlists;

import jakarta.validation.constraints.NotBlank;

/** A wordlist folder to create. */
public record NewFolderRequest(@NotBlank String name, Long parentId) {}
