package com.martecyber.ares.detections;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "detection_remote_ref", schema = "ares")
public class DetectionRemoteRef {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "detection_id", nullable = false)
    private Long detectionId;

    @Column(name = "integration_id", nullable = false)
    private Long integrationId;

    @Column(name = "source_type", nullable = false, length = 64)
    private String sourceType;

    @Column(name = "external_id", nullable = false)
    private String externalId;

    @Column(name = "scope", length = 64)
    private String scope;

    @Enumerated(EnumType.STRING)
    @Column(name = "remote_status", nullable = false, length = 20)
    private RemoteStatus remoteStatus;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public DetectionRemoteRef() {}

    public DetectionRemoteRef(Long detectionId, Long integrationId, String sourceType) {
        this.detectionId = detectionId;
        this.integrationId = integrationId;
        this.sourceType = sourceType;
    }

    public void update(RemoteRecord record) {
        this.externalId = record.externalId();
        this.scope = record.scope();
        this.remoteStatus = record.status();
        this.updatedAt = OffsetDateTime.now();
    }

    public RemoteRecord toRecord() { return new RemoteRecord(externalId, scope, remoteStatus); }

    public Long getDetectionId()          { return detectionId; }
    public Long getIntegrationId()        { return integrationId; }
    public String getSourceType()         { return sourceType; }
    public RemoteStatus getRemoteStatus() { return remoteStatus; }
}
