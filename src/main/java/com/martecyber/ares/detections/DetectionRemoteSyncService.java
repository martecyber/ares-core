package com.martecyber.ares.detections;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Two-way status sync between detections and their source tool records. */
@Service
public class DetectionRemoteSyncService {

    private static final Logger log = LoggerFactory.getLogger(DetectionRemoteSyncService.class);
    private static final Set<String> OPEN = Set.of("new", "reopened", "affected");
    private static final Set<String> CLOSED = Set.of("fixed", "not_affected", "ignored");

    private final DetectionRepository detectionRepo;
    private final DetectionRemoteRefRepository refRepo;
    private final DetectionStatusHistoryRepository historyRepo;
    private final Map<String, DetectionStatusSyncHandler> handlers = new ConcurrentHashMap<>();
    /** Serialises pushes per detection so two quick changes cannot land out of order. */
    private final Object[] locks = new Object[32];

    public DetectionRemoteSyncService(DetectionRepository detectionRepo,
                                      DetectionRemoteRefRepository refRepo,
                                      DetectionStatusHistoryRepository historyRepo) {
        this.detectionRepo = detectionRepo;
        this.refRepo = refRepo;
        this.historyRepo = historyRepo;
        for (int i = 0; i < locks.length; i++) locks[i] = new Object();
    }

    public void registerHandler(DetectionStatusSyncHandler handler) {
        handlers.put(handler.sourceType(), handler);
    }

    public void unregisterHandler(DetectionStatusSyncHandler handler) {
        handlers.remove(handler.sourceType(), handler);
    }

    // ── Inbound (used by imports) ────────────────────────────────────────────

    public Optional<Long> findDetectionId(Long projectId, Long integrationId, RemoteRecord record) {
        if (integrationId == null || record == null) return Optional.empty();
        return refRepo.findDetectionIds(projectId, integrationId, record.externalId()).stream().findFirst();
    }

    public Optional<DetectionRemoteRef> findRef(Long detectionId, Long integrationId) {
        if (integrationId == null) return Optional.empty();
        return refRepo.findByDetectionIdAndIntegrationId(detectionId, integrationId);
    }

    public void saveRef(Long detectionId, Long integrationId, String sourceType, RemoteRecord record) {
        if (integrationId == null || record == null) return;
        DetectionRemoteRef ref = findRef(detectionId, integrationId)
            .orElseGet(() -> new DetectionRemoteRef(detectionId, integrationId, sourceType));
        ref.update(record);
        refRepo.save(ref);
    }

    /** Status for a detection first seen with this remote status. */
    public static String initialStatus(RemoteStatus remote) {
        return switch (remote) {
            case ACTIVE -> "new";
            case FIXED -> "fixed";
            case NOT_AFFECTED -> "not_affected";
            case IGNORED -> "ignored";
        };
    }

    /**
     * Status an existing detection moves to given what its source reports, or empty to keep it.
     *
     * @param current  the detection's status in Ares
     * @param lastSeen the remote status at the previous sync or push; null if never linked
     * @param incoming the remote status now
     */
    public static Optional<String> resolveStatus(String current, RemoteStatus lastSeen, RemoteStatus incoming) {
        // The source did not change, so whatever differs was decided in Ares: keep it.
        if (lastSeen == incoming) return Optional.empty();
        // Research Boards own this status until they resolve it.
        if ("under_investigation".equals(current)) return Optional.empty();

        if (incoming == RemoteStatus.ACTIVE) {
            // Without history, an analyst's not_affected/ignored wins over a merely-active record.
            boolean reopen = lastSeen == null ? "fixed".equals(current) : CLOSED.contains(current);
            return reopen ? Optional.of("reopened") : Optional.empty();
        }
        String target = initialStatus(incoming);
        if (target.equals(current)) return Optional.empty();
        if (lastSeen == null) {
            boolean mayClose = OPEN.contains(current)
                || ("fixed".equals(current) && incoming != RemoteStatus.FIXED);
            return mayClose ? Optional.of(target) : Optional.empty();
        }
        return Optional.of(target);
    }

    // ── Outbound ─────────────────────────────────────────────────────────────

    static Optional<RemoteStatus> remoteTarget(String aresStatus) {
        return Optional.ofNullable(switch (aresStatus) {
            case "reopened", "affected", "under_investigation" -> RemoteStatus.ACTIVE;
            case "fixed" -> RemoteStatus.FIXED;
            case "not_affected" -> RemoteStatus.NOT_AFFECTED;
            case "ignored" -> RemoteStatus.IGNORED;
            default -> null;
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void onStatusChangedByUser(DetectionStatusChangedByUserEvent event) {
        synchronized (locks[Math.floorMod(Long.hashCode(event.detectionId()), locks.length)]) {
            push(event.detectionId());
        }
    }

    /** Sends the detection's current status to every linked source that doesn't already have it.
     *  The outcome, success or failure, is written to the detection's history. */
    void push(Long detectionId) {
        var refs = refRepo.findByDetectionId(detectionId);
        if (refs.isEmpty()) return;
        Optional<RemoteStatus> target = detectionRepo.findById(detectionId)
            .flatMap(d -> remoteTarget(d.getStatus()));
        if (target.isEmpty()) return;

        for (DetectionRemoteRef ref : refs) {
            if (ref.getRemoteStatus() == target.get()) continue;
            DetectionStatusSyncHandler handler = handlers.get(ref.getSourceType());
            if (handler == null) continue;
            String label = ref.getSourceType() + " (" + target.get().name().toLowerCase() + ")";
            try {
                RemoteRecord record = ref.toRecord();
                String scope = handler.push(ref.getIntegrationId(), record, target.get());
                ref.update(new RemoteRecord(record.externalId(), scope, target.get()));
                refRepo.save(ref);
                record(detectionId, "remote_synced", "Status sent to " + label);
            } catch (Exception e) {
                log.warn("Could not send status of detection {} to {}: {}", detectionId, label, e.getMessage());
                record(detectionId, "remote_sync_failed", "Could not send status to " + label + ": " + e.getMessage());
            }
        }
    }

    private void record(Long detectionId, String eventType, String note) {
        historyRepo.save(new DetectionStatusHistory(
            detectionId, eventType, null, null, null, null, note, OffsetDateTime.now()));
    }
}
