package com.martecyber.ares.detections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static com.martecyber.ares.detections.DetectionRemoteSyncService.resolveStatus;
import static com.martecyber.ares.detections.RemoteStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DetectionRemoteSyncServiceTest {

    private DetectionRepository detectionRepo;
    private DetectionRemoteRefRepository refRepo;
    private DetectionStatusHistoryRepository historyRepo;
    private DetectionStatusSyncHandler handler;
    private DetectionRemoteSyncService service;
    private DetectionRemoteRef ref;
    private Detection detection;

    @BeforeEach
    void setUp() {
        detectionRepo = mock(DetectionRepository.class);
        refRepo = mock(DetectionRemoteRefRepository.class);
        historyRepo = mock(DetectionStatusHistoryRepository.class);
        handler = mock(DetectionStatusSyncHandler.class);
        when(handler.sourceType()).thenReturn("tool");
        service = new DetectionRemoteSyncService(detectionRepo, refRepo, historyRepo);
        service.registerHandler(handler);

        ref = new DetectionRemoteRef(1L, 7L, "tool");
        ref.update(new RemoteRecord("ext-1", null, ACTIVE));
        detection = new Detection();
        when(refRepo.findByDetectionId(1L)).thenReturn(List.of(ref));
        when(detectionRepo.findById(1L)).thenReturn(Optional.of(detection));
    }

    @Test
    void unchangedRemoteStatusNeverOverridesAres() {
        assertEquals(Optional.empty(), resolveStatus("fixed", ACTIVE, ACTIVE));
        assertEquals(Optional.empty(), resolveStatus("reopened", FIXED, FIXED));
    }

    @Test
    void remoteChangesAreApplied() {
        assertEquals(Optional.of("fixed"), resolveStatus("new", ACTIVE, FIXED));
        assertEquals(Optional.of("not_affected"), resolveStatus("affected", ACTIVE, NOT_AFFECTED));
        assertEquals(Optional.of("ignored"), resolveStatus("fixed", FIXED, IGNORED));
        assertEquals(Optional.of("reopened"), resolveStatus("not_affected", NOT_AFFECTED, ACTIVE));
        assertEquals(Optional.empty(), resolveStatus("affected", FIXED, ACTIVE));
        assertEquals(Optional.empty(), resolveStatus("under_investigation", ACTIVE, FIXED));
    }

    @Test
    void firstLinkKeepsAnalystClosures() {
        assertEquals(Optional.of("fixed"), resolveStatus("new", null, FIXED));
        assertEquals(Optional.of("reopened"), resolveStatus("fixed", null, ACTIVE));
        assertEquals(Optional.empty(), resolveStatus("ignored", null, ACTIVE));
        assertEquals(Optional.empty(), resolveStatus("not_affected", null, FIXED));
    }

    @Test
    void pushSendsTheCurrentStatusAndRemembersIt() throws Exception {
        detection.setStatus("fixed");
        service.push(1L);

        verify(handler).push(7L, new RemoteRecord("ext-1", null, ACTIVE), FIXED);
        assertEquals(FIXED, ref.getRemoteStatus());
        verify(historyRepo).save(argThat(h -> "remote_synced".equals(h.getEventType())));
    }

    @Test
    void failedPushKeepsTheLastKnownRemoteStatusAndIsRecorded() throws Exception {
        detection.setStatus("fixed");
        when(handler.push(any(), any(), any())).thenThrow(new RuntimeException("HTTP 403"));
        service.push(1L);

        assertEquals(ACTIVE, ref.getRemoteStatus());
        verify(historyRepo).save(argThat(h -> "remote_sync_failed".equals(h.getEventType())
            && h.getNote().contains("HTTP 403")));
    }

    @Test
    void nothingIsSentWhenTheSourceAlreadyHasThatStatus() throws Exception {
        detection.setStatus("affected");
        service.push(1L);

        verify(handler, never()).push(any(), any(), any());
    }
}
