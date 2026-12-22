package com.martecyber.ares.jobs;

import com.martecyber.ares.common.ConflictException;
import com.martecyber.ares.common.NotFoundException;
import com.martecyber.ares.jobs.dto.CreateJobRequest;
import com.martecyber.ares.jobs.dto.JobDto;
import com.martecyber.ares.jobs.dto.UpdateJobRequest;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class JobService {

    private static final Logger log = LoggerFactory.getLogger(JobService.class);

    private final JobRepository repo;

    public JobService(JobRepository repo) { this.repo = repo; }

    /** Runs long jobs off the request thread. Its own pool, so a slow sync never takes a web
     *  thread (or a Spring {@code @Async} worker) with it. */
    private static final ExecutorService BACKGROUND = Executors.newFixedThreadPool(4, new java.util.concurrent.ThreadFactory() {
        private final AtomicInteger n = new AtomicInteger();
        @Override public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "job-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        }
    });

    private final Object exclusiveLock = new Object();

    private static final Set<String> SORT_FIELDS = Set.of("id", "type", "status", "createdAt", "startedAt", "completedAt");

    public Page<JobDto> list(Long organizationId, Long projectId, List<String> types, List<String> statuses,
                             String sortBy, String sortDir, int page, int size) {
        return list(organizationId, projectId, types, statuses, sortBy, sortDir, page, size, null);
    }

    /** @param visibleOrgIds platform jobs (no org) plus jobs of these orgs; null = no restriction. */
    public Page<JobDto> list(Long organizationId, Long projectId, List<String> types, List<String> statuses,
                             String sortBy, String sortDir, int page, int size, Set<Long> visibleOrgIds) {
        String col = SORT_FIELDS.contains(sortBy) ? sortBy : "createdAt";
        Sort.Direction dir = "ASC".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(dir, col));
        List<String> typeList   = (types    == null || types.isEmpty())    ? null : types;
        List<String> statusList = (statuses == null || statuses.isEmpty()) ? null : statuses;
        Specification<Job> spec = Specification
            .where(organizationId == null ? null : (Specification<Job>) (root, q, cb) -> cb.equal(root.get("organizationId"), organizationId))
            .and(projectId == null ? null : (Specification<Job>) (root, q, cb) -> cb.equal(root.get("projectId"), projectId))
            .and(typeList   == null ? null : (root, q, cb) -> root.get("type").in(typeList))
            .and(statusList == null ? null : (root, q, cb) -> root.get("status").in(statusList))
            .and(visibleOrgIds == null ? null : (root, q, cb) -> visibleOrgIds.isEmpty()
                ? cb.isNull(root.get("organizationId"))
                : cb.or(cb.isNull(root.get("organizationId")), root.get("organizationId").in(visibleOrgIds)));
        return repo.findAll(spec, pageable).map(JobDto::from);
    }

    /** Owning organization of a job (null for platform-wide jobs) — for access checks. */
    public Long organizationIdOf(Long id) {
        return repo.findById(id).map(Job::getOrganizationId).orElseThrow(() -> NotFoundException.of("job", id));
    }

    public JobDto get(Long id) {
        return repo.findById(id).map(JobDto::from).orElseThrow(() -> NotFoundException.of("job", id));
    }

    @Transactional
    public JobDto create(CreateJobRequest req) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        Long createdBy = null;
        if (auth != null && auth.getName() != null && !"anonymousUser".equals(auth.getName())) {
            try { createdBy = Long.parseLong(auth.getName()); } catch (NumberFormatException ignored) {}
        }
        Job j = new Job();
        j.setType(req.type());
        j.setOrganizationId(req.organizationId());
        j.setProjectId(req.projectId());
        j.setCreatedBy(createdBy);
        j.setPayload(req.payload());
        OffsetDateTime now = OffsetDateTime.now();
        j.setCreatedAt(now);
        j.setUpdatedAt(now);
        return JobDto.from(repo.save(j));
    }

    /**
     * Creates the job unless one of {@code exclusiveWith} is still pending or running, in which
     * case nothing is created and a 409 explains which one is in the way. The check and the
     * insert happen under one lock, so two simultaneous requests cannot both get through.
     * (One application instance is assumed.)
     */
    public JobDto createExclusive(CreateJobRequest req, Collection<String> exclusiveWith) {
        synchronized (exclusiveLock) {
            var running = repo.findFirstByTypeInAndStatusInOrderByIdDesc(exclusiveWith, List.of("pending", "running"));
            if (running.isPresent()) {
                Job j = running.get();
                throw new ConflictException("This is already in progress (job #" + j.getId() + ", " + j.getStatus()
                    + ", " + (j.getProgress() == null ? 0 : j.getProgress()) + "%). Wait for it to finish.");
            }
            return create(req);
        }
    }

    /** Runs {@code work} on a background thread. Whatever it throws ends the job as failed; the
     *  work itself is expected to report its own progress and normal outcome. */
    public void runAsync(Long jobId, Runnable work) {
        BACKGROUND.execute(() -> {
            try {
                work.run();
            } catch (Throwable t) {
                log.error("Job {} failed", jobId, t);
                try { update(jobId, new UpdateJobRequest("failed", null, null, String.valueOf(t.getMessage()))); }
                catch (Exception ignored) { }
            }
        });
    }

    /** The newest job whose type is one of {@code types}, if any. */
    public java.util.Optional<JobDto> latestOfTypes(Collection<String> types) {
        return repo.findFirstByTypeInOrderByIdDesc(types).map(JobDto::from);
    }

    @Transactional
    public JobDto update(Long id, UpdateJobRequest req) {
        Job j = repo.findById(id).orElseThrow(() -> NotFoundException.of("job", id));
        if (req.status() != null) {
            // Never overwrite a terminal state — prevents async tasks finishing after cancellation
            // from flipping the status back to completed/failed.
            boolean alreadyTerminal = List.of("completed", "failed", "cancelled").contains(j.getStatus());
            if (!alreadyTerminal) {
                j.setStatus(req.status());
                if ("running".equals(req.status()) && j.getStartedAt() == null) j.setStartedAt(OffsetDateTime.now());
                if (List.of("completed", "failed", "cancelled").contains(req.status())) j.setCompletedAt(OffsetDateTime.now());
            }
        }
        if (req.progress() != null) j.setProgress(req.progress());
        if (req.result() != null) j.setResult(req.result());
        if (req.error() != null) j.setError(req.error());
        j.setUpdatedAt(OffsetDateTime.now());
        return JobDto.from(repo.save(j));
    }

    @Transactional
    public void cancel(Long id) {
        Job j = repo.findById(id).orElseThrow(() -> NotFoundException.of("job", id));
        j.setStatus("cancelled");
        j.setCompletedAt(OffsetDateTime.now());
        j.setUpdatedAt(OffsetDateTime.now());
        repo.save(j);
    }

    public boolean isCancelled(Long jobId) {
        return repo.existsByIdAndStatus(jobId, "cancelled");
    }

    public long countActive() {
        return repo.countByStatusIn(List.of("pending", "running"));
    }

    /** True if a pending/running job of the given type already exists for the project —
     *  used to prevent overlapping syncs (e.g. two Tenable export runs racing each other). */
    public boolean existsActiveByProjectAndType(Long projectId, String type) {
        return repo.existsByProjectIdAndTypeAndStatusIn(projectId, type, List.of("pending", "running"));
    }

}
