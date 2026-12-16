package com.martecyber.ares.common;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EntityCodesTest {

    @Test
    void projectCodeKeepsTheOrganizationPrefixOrAddsIt() {
        assertEquals("ACME-CORP-WEB_1", EntityCodes.projectCode("acme-corp-web_1", "acme-corp"));
        assertEquals("ACME-CORP-WEB", EntityCodes.projectCode(" web ", "acme-corp"));
    }

    @Test
    void projectCodeRejectsSuffixesThatCannotBeAPathSegment() {
        for (String bad : List.of("a/b", "a b", "2026", "new", "ACME-")) {
            assertThrows(IllegalArgumentException.class, () -> EntityCodes.projectCode(bad, "acme"), bad);
        }
    }

    @Test
    void nextNumberFollowsTheHighestOneInsteadOfCounting() {
        List<String> used = List.of("P-1", "P-7", "P-26-Q4-9", "P-TEMP-12", "OTHER-30");
        assertEquals(8, EntityCodes.nextNumber("P-", used));
        assertEquals(10, EntityCodes.nextNumber("P-26-Q4-", used));
        assertEquals(1, EntityCodes.nextNumber("P-26-Q3-", used));
    }
}
