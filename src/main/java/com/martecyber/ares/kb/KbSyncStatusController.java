package com.martecyber.ares.kb;

import com.martecyber.ares.jobs.JobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Where each knowledge-base sync stands: the latest job of every group, running or finished. */
@Tag(name = "Knowledge Base")
@RestController
@RequestMapping("/api/v1/kb/sync-jobs")
public class KbSyncStatusController {

    public record KbSyncJobStatus(String group, Long jobId, String type, String status, int progress,
                                  String error, String result, OffsetDateTime startedAt,
                                  OffsetDateTime completedAt, OffsetDateTime updatedAt) { }

    private final JobService jobs;

    public KbSyncStatusController(JobService jobs) { this.jobs = jobs; }

    /** Groups that never ran are left out. */
    @Operation(summary = "Latest sync job per source", operationId = "listKbSyncJobs")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<KbSyncJobStatus> latest() {
        List<KbSyncJobStatus> out = new ArrayList<>();
        KbSyncGroups.BASE_TYPES.forEach((group, base) ->
            jobs.latestOfTypes(KbSyncGroups.typesOf(base)).ifPresent(j -> out.add(new KbSyncJobStatus(
                group, j.id(), j.type(), j.status(), j.progress() == null ? 0 : j.progress(), j.error(),
                j.result(), j.startedAt(), j.completedAt(), j.updatedAt()))));
        return out;
    }
}
