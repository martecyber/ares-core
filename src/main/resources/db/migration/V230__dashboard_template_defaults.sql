SET search_path TO ares, public;

-- Which dashboard templates a new scope starts with. project_type_id is for PROJECT templates only; null there
-- means "project types with no default of their own".
CREATE TABLE dashboard_template_default (
    id              BIGSERIAL PRIMARY KEY,
    template_id     BIGINT NOT NULL REFERENCES dashboard(id) ON DELETE CASCADE,
    project_type_id BIGINT REFERENCES project_type(id) ON DELETE CASCADE,
    is_primary      BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX ux_dashboard_template_default ON dashboard_template_default (template_id, COALESCE(project_type_id, 0));

-- Shipped definitions already turned into templates, so that editing or deleting one sticks.
CREATE TABLE dashboard_template_import (
    source_key  VARCHAR(200) PRIMARY KEY,
    version     INTEGER NOT NULL,
    template_id BIGINT REFERENCES dashboard(id) ON DELETE SET NULL,
    fingerprint VARCHAR(64) NOT NULL
);
