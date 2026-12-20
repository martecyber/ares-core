package com.martecyber.ares.kb.attack;

import java.util.Map;

/**
 * The three MITRE ATT&CK matrices Ares syncs, as the {@code matrix} column stores them, with the
 * display label and the camel-case suffix report templates use ({@code referencesAttackEnterprise}…).
 * ATT&CK ids never repeat across matrices (T1xxx enterprise/mobile, T0xxx ICS), so a technique id
 * alone identifies its matrix.
 */
public final class AttackMatrices {

    public static final String ENTERPRISE = "enterprise-attack";
    public static final String MOBILE = "mobile-attack";
    public static final String ICS = "ics-attack";

    private static final Map<String, String> LABELS = Map.of(ENTERPRISE, "Enterprise", MOBILE, "Mobile", ICS, "ICS");
    private static final Map<String, String> KEYS = Map.of(ENTERPRISE, "Enterprise", MOBILE, "Mobile", ICS, "Ics");

    private AttackMatrices() {}

    public static String label(String matrix) { return LABELS.getOrDefault(matrix, matrix == null ? "" : matrix); }

    /** Suffix for the per-matrix report variables, or null for an unknown matrix. */
    public static String key(String matrix) { return KEYS.get(matrix); }

    public static java.util.Collection<String> keys() { return KEYS.values(); }
}
