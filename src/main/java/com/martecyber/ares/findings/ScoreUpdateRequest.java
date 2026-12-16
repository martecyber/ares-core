package com.martecyber.ares.findings;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Fields of a score to change; omitted ones are left as they are. {@code ssvcLeafNodeId} is the
 * exception: sending it as null clears it, so it has to be told apart from not sending it.
 */
public record ScoreUpdateRequest(java.math.BigDecimal score, String vector, Boolean isDefault, String comment,
                                 JsonNode ssvcLeafNodeId) {}
