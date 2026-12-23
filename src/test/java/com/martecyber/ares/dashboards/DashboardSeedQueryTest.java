package com.martecyber.ares.dashboards;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardSeedQueryTest {

    /** A finding counts as open until it is closed, even once all its assets are remediated. */
    @Test
    void shippedTilesCountUnclosedFindingsNotOpenAffections() throws IOException {
        String all;
        try (var files = Files.list(Path.of("src/main/resources/dashboards"))) {
            all = files.map(f -> {
                try { return Files.readString(f); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
            }).collect(Collectors.joining());
        }
        assertThat(all).doesNotContain("isOpen ==").contains("status IN [open, in_review]");
    }
}
