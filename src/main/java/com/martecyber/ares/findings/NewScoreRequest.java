package com.martecyber.ares.findings;

import jakarta.validation.constraints.NotNull;

/** A score to add to a finding. */
public record NewScoreRequest(@NotNull Long typeId, @NotNull java.math.BigDecimal score, String vector, Boolean isDefault,
                              String comment, Long ssvcLeafNodeId) {}
