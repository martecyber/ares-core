-- last_seen_reported: last_seen holds the source tool's own date, not the time of an import.
-- dedup_discriminator: what tells apart findings of the same type that share an identity asset
-- (e.g. 'port:443/tcp').
-- source_acceptance: set while the source tool reports the finding as accepted/ignored.
-- 'applied' = that is why the detection is ignored here, so it reopens when the source takes it
-- back; 'seen' = the detection's status is the analyst's own and is left alone.
ALTER TABLE ares.detection
    ADD COLUMN dedup_discriminator VARCHAR(100),
    ADD COLUMN source_acceptance   VARCHAR(10),
    ADD COLUMN last_seen_reported  BOOLEAN NOT NULL DEFAULT FALSE;
