package com.martecyber.ares.kb.attack;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tells report/email renderers which ATT&CK matrix each ATT&CK reference belongs to. References
 * only store the technique id (the title); the matrix comes from the KB, where ids are unique
 * across matrices. Works on the plain reference maps those renderers already build.
 */
@Component
public class AttackReferences {

    public static final String CATALOG = "ATT&CK";

    private final AttackTechniqueRepository techniques;

    public AttackReferences(AttackTechniqueRepository techniques) {
        this.techniques = techniques;
    }

    /** Adds {@code matrix} (label, e.g. "Enterprise"), {@code matrixCode} ("enterprise-attack") and
     *  {@code attackId} to every ATT&CK reference in the list. Unknown techniques get empty values. */
    public void annotate(List<Map<String, Object>> refs) {
        List<String> ids = refs.stream()
            .filter(r -> CATALOG.equals(r.get("catalog")))
            .map(r -> String.valueOf(r.get("title")))
            .distinct().toList();
        if (ids.isEmpty()) return;
        Map<String, String> matrixById = new LinkedHashMap<>();
        techniques.findAllByAttackIdIn(ids).forEach(t -> matrixById.putIfAbsent(t.getAttackId(), t.getMatrix()));
        for (Map<String, Object> r : refs) {
            if (!CATALOG.equals(r.get("catalog"))) continue;
            String code = matrixById.get(String.valueOf(r.get("title")));
            r.put("matrixCode", code == null ? "" : code);
            r.put("matrix", code == null ? "" : AttackMatrices.label(code));
        }
    }

    /** The annotated ATT&CK references split by matrix, keyed by {@link AttackMatrices#key} suffix
     *  ("Enterprise"/"Mobile"/"Ics"). Every matrix key is present, empty when nothing belongs to it. */
    public Map<String, List<Map<String, Object>>> splitByMatrix(List<Map<String, Object>> refs) {
        Map<String, List<Map<String, Object>>> out = new LinkedHashMap<>();
        AttackMatrices.keys().stream().sorted().forEach(k -> out.put(k, new ArrayList<>()));
        for (Map<String, Object> r : refs) {
            if (!CATALOG.equals(r.get("catalog"))) continue;
            String key = AttackMatrices.key(String.valueOf(r.get("matrixCode")));
            if (key != null) out.get(key).add(r);
        }
        return out;
    }
}
