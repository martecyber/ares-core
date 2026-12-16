-- Codes a finding used to have (draft -> published, moved iteration).
CREATE TABLE ares.finding_code_history (
    id          BIGSERIAL PRIMARY KEY,
    finding_id  BIGINT      NOT NULL REFERENCES ares.finding(id) ON DELETE CASCADE,
    code        VARCHAR(70) NOT NULL,
    replaced_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_finding_code_history_code ON ares.finding_code_history (code);
CREATE INDEX ix_finding_code_history_finding ON ares.finding_code_history (finding_id);
