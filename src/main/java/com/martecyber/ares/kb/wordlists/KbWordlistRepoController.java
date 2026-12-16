package com.martecyber.ares.kb.wordlists;

import com.martecyber.ares.jobs.JobQueuedResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/wordlists/repos")
public class KbWordlistRepoController {

    private final KbWordlistRepoRepository repoRepo;
    private final GithubRepoSyncService syncService;

    public KbWordlistRepoController(KbWordlistRepoRepository repoRepo,
                                     GithubRepoSyncService syncService) {
        this.repoRepo = repoRepo;
        this.syncService = syncService;
    }

    @Operation(summary = "List kb wordlist repos", operationId = "listKbWordlistRepos")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<KbWordlistRepoDto> list() {
        return repoRepo.findAll().stream().map(KbWordlistRepoDto::from).toList();
    }

    @Operation(summary = "Create kb wordlist repo", operationId = "createKbWordlistRepo")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public KbWordlistRepoDto create(@Valid @RequestBody CreateRepoRequest req) {
        KbWordlistRepo r = new KbWordlistRepo();
        r.setRepoUrl(req.repoUrl());
        r.setBranch(req.branch() != null ? req.branch() : "main");
        r.setPathFilter(req.pathFilter());
        r.setGithubToken(req.githubToken());
        r.setImportAllTypes(req.importAllTypes());
        r.setAutoSync(req.autoSync());
        r.setSyncIntervalHours(req.syncIntervalHours() > 0 ? req.syncIntervalHours() : 24);
        r.setLastSyncStatus("idle");
        r.setCreatedAt(OffsetDateTime.now());
        return KbWordlistRepoDto.from(repoRepo.save(r));
    }

    @Operation(summary = "Update kb wordlist repo", operationId = "updateKbWordlistRepo")
    @PatchMapping("/{repoId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public KbWordlistRepoDto update(@PathVariable("repoId") Long id, @Valid @RequestBody UpdateRepoRequest req) {
        KbWordlistRepo r = repoRepo.findById(id).orElseThrow();
        if (req.branch() != null)           r.setBranch(req.branch());
        if (req.pathFilter() != null)        r.setPathFilter(req.pathFilter());
        if (req.githubToken() != null)       r.setGithubToken(req.githubToken().isBlank() ? null : req.githubToken());
        if (req.importAllTypes() != null)    r.setImportAllTypes(req.importAllTypes());
        if (req.autoSync() != null)          r.setAutoSync(req.autoSync());
        if (req.syncIntervalHours() != null) r.setSyncIntervalHours(req.syncIntervalHours());
        return KbWordlistRepoDto.from(repoRepo.save(r));
    }

    @Operation(summary = "Delete kb wordlist repo", operationId = "deleteKbWordlistRepo")
    @DeleteMapping("/{repoId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("repoId") Long id) {
        repoRepo.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Sync (kb wordlist repo)", operationId = "syncKbWordlistRepo")
    @PostMapping("/{repoId}/sync")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.ACCEPTED)
    public JobQueuedResponse sync(@PathVariable("repoId") Long id) {
        Long jobId = syncService.syncAsync(id);
        return new JobQueuedResponse(jobId, "sync_started");
    }

    public record CreateRepoRequest(
        String repoUrl, String branch, String pathFilter,
        String githubToken, boolean importAllTypes, boolean autoSync, int syncIntervalHours
    ) {}

    public record UpdateRepoRequest(
        String branch, String pathFilter, String githubToken,
        Boolean importAllTypes, Boolean autoSync, Integer syncIntervalHours
    ) {}
}
