package com.martecyber.ares.findings;

import com.martecyber.ares.common.EntityCodes;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** The only place finding codes are numbered and replaced. */
@Component
public class FindingCodes {

    private final FindingRepository findings;
    private final FindingCodeHistoryRepository history;

    public FindingCodes(FindingRepository findings, FindingCodeHistoryRepository history) {
        this.findings = findings;
        this.history = history;
    }

    /** {@code prefix} plus the next free number. A number once used is never handed out again. */
    public String next(String prefix) {
        List<String> used = new ArrayList<>(findings.findCodesStartingWith(prefix));
        used.addAll(history.findCodesStartingWith(prefix));
        return prefix + EntityCodes.nextNumber(prefix, used);
    }

    /** Assigns {@code newCode}, remembering the previous one. */
    public void replace(Finding finding, String newCode) {
        String old = finding.getCode();
        if (old != null && !old.equals(newCode)) {
            history.save(new FindingCodeHistory(finding.getId(), old, OffsetDateTime.now()));
        }
        finding.setCode(newCode);
    }
}
