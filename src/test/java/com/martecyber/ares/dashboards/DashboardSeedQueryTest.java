package com.martecyber.ares.dashboards;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardSeedQueryTest {

    /** A finding counts as open until it is closed, even once all its assets are remediated. */
    @Test
    void seededTilesCountUnclosedFindingsNotOpenAffections() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/martecyber/ares/dashboards/DashboardService.java"));
        assertThat(source)
            .doesNotContain("isOpen == true")
            .contains("status IN [open, in_review]");
    }
}
