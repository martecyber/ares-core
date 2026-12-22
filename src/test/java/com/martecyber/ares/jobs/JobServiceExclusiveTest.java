package com.martecyber.ares.jobs;

import com.martecyber.ares.common.ConflictException;
import com.martecyber.ares.jobs.dto.CreateJobRequest;
import com.martecyber.ares.kb.KbSyncGroups;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/** A job that excludes others is refused while one is pending or running; no Spring context. */
class JobServiceExclusiveTest {

    private JobRepository repo;
    private JobService service;

    @BeforeEach
    void setUp() {
        repo = mock(JobRepository.class);
        service = new JobService(repo);
        when(repo.save(any(Job.class))).thenAnswer(inv -> {
            Job j = inv.getArgument(0);
            withId(j, 7L);
            return j;
        });
    }

    private static void withId(Job j, long id) {
        try {
            var f = Job.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(j, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Job active(long id, String type, String status, int progress) {
        Job j = new Job();
        withId(j, id);
        j.setType(type);
        j.setStatus(status);
        j.setProgress(progress);
        return j;
    }

    @Test
    void createsTheJobWhenNothingExcludesIt() {
        when(repo.findFirstByTypeInAndStatusInOrderByIdDesc(anyCollection(), anyCollection())).thenReturn(Optional.empty());

        var job = service.createExclusive(new CreateJobRequest("kb_sync_cve", null, null, null),
            KbSyncGroups.typesOf("kb_sync_cve"));

        assertEquals(7L, job.id());
        verify(repo).save(any(Job.class));
    }

    @Test
    void refusesWhileOneIsRunningAndSaysWhich() {
        when(repo.findFirstByTypeInAndStatusInOrderByIdDesc(anyCollection(), anyCollection()))
            .thenReturn(Optional.of(active(5, "kb_sync_cve_full", "running", 42)));

        var ex = assertThrows(ConflictException.class, () ->
            service.createExclusive(new CreateJobRequest("kb_sync_cve", null, null, null),
                KbSyncGroups.typesOf("kb_sync_cve")));

        assertTrue(ex.getMessage().contains("#5"), ex.getMessage());
        assertTrue(ex.getMessage().contains("42%"), ex.getMessage());
        verify(repo, never()).save(any(Job.class));
    }

    @Test
    void updateAndFullDownloadExcludeEachOther() {
        assertEquals(List.of("kb_sync_cve", "kb_sync_cve_full"), KbSyncGroups.typesOf("kb_sync_cve"));
        assertEquals(List.of("kb_sync_cve", "kb_sync_cve_full"), KbSyncGroups.typesOf("kb_sync_cve_full"));
        assertEquals(List.of("kb_sync_vulncheck_kev", "kb_sync_vulncheck_kev_full"),
            KbSyncGroups.typesOf("kb_sync_vulncheck_kev_full"));
    }

    @Test
    void aJobThatThrowsEndsAsFailed() throws Exception {
        Job j = active(9, "kb_sync_cwe", "running", 3);
        when(repo.findById(9L)).thenReturn(Optional.of(j));
        CountDownLatch done = new CountDownLatch(1);
        when(repo.save(any(Job.class))).thenAnswer(inv -> {
            if ("failed".equals(((Job) inv.getArgument(0)).getStatus())) done.countDown();
            return inv.getArgument(0);
        });

        service.runAsync(9L, () -> { throw new IllegalStateException("boom"); });

        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals("failed", j.getStatus());
        assertEquals("boom", j.getError());
    }
}
