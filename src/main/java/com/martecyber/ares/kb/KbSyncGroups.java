package com.martecyber.ares.kb;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The knowledge-base syncs, grouped by what they write to. Only one job of a group may be pending
 * or running at a time: an update and a full download of the same source share a group because
 * they work on the same data (for CVE, the same git clone).
 */
public final class KbSyncGroups {

    private KbSyncGroups() { }

    /** Group key to the job type of its update sync; the full download adds a {@code _full} suffix. */
    public static final Map<String, String> BASE_TYPES = baseTypes();

    private static Map<String, String> baseTypes() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("cve", "kb_sync_cve");
        m.put("cisa_kev", "kb_sync_kev");
        m.put("vulncheck_kev", "kb_sync_vulncheck_kev");
        m.put("cwe", "kb_sync_cwe");
        m.put("capec", "kb_sync_capec");
        m.put("attack", "kb_sync_attack");
        m.put("owasp", "kb_sync_owasp");
        m.put("exploitdb", "kb_sync_exploitdb");
        m.put("vulncheck_xdb", "kb_sync_vulncheck_xdb");
        return m;
    }

    /** Every job type that excludes {@code jobType}: its own and its update/full counterpart. */
    public static List<String> typesOf(String jobType) {
        String base = jobType.endsWith("_full") ? jobType.substring(0, jobType.length() - "_full".length()) : jobType;
        return List.of(base, base + "_full");
    }
}
