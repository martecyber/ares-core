-- Link between a detection and the source tool's own record, per integration instance. Lets a
-- re-sync recognise the record, tell a remote status change apart from a stale value, and write
-- status changes made in Ares back to the source.
CREATE TABLE ares.detection_remote_ref (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    detection_id   BIGINT       NOT NULL REFERENCES ares.detection(id) ON DELETE CASCADE,
    integration_id BIGINT       NOT NULL REFERENCES ares.integration(id) ON DELETE CASCADE,
    source_type    VARCHAR(64)  NOT NULL,
    external_id    VARCHAR(255) NOT NULL,
    scope          VARCHAR(64),
    remote_status  VARCHAR(20)  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE (detection_id, integration_id)
);

CREATE INDEX ix_detection_remote_ref_external ON ares.detection_remote_ref(integration_id, external_id);
