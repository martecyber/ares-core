SET search_path TO ares, public;

-- Organizations that already have dashboards get "Exposure" beside them. Scopes opened for the first time get
-- their dashboards from the templates declared as defaults (V230).
WITH added AS (
    INSERT INTO dashboard (level, scope_id, name, is_default)
    SELECT DISTINCT 'ORGANIZATION', d.scope_id, 'Exposure', FALSE
    FROM dashboard d
    WHERE d.level = 'ORGANIZATION' AND NOT d.is_template
      AND NOT EXISTS (SELECT 1 FROM dashboard x
                      WHERE x.level = d.level AND x.scope_id = d.scope_id AND NOT x.is_template AND x.name = 'Exposure')
    RETURNING id
)
INSERT INTO dashboard_widget (dashboard_id, type, title, config, pos_x, pos_y, width, height)
SELECT added.id, w.type, w.title, w.config, w.pos_x, w.pos_y, w.width, w.height
FROM added
CROSS JOIN (VALUES
    ('AQL_COUNT', 'SLA exceeded', jsonb_build_object('entity', 'finding', 'aql', 'slaDeadline != null AND slaDeadline < now AND isDraft == false AND status IN [open, in_review]', 'tone', 'red'), 0, 0, 3, 2),
    ('AQL_COUNT', 'Due in 7 days', jsonb_build_object('entity', 'finding', 'aql', 'slaDeadline != null AND slaDeadline >= now AND slaDeadline <= now+7d AND isDraft == false AND status IN [open, in_review]', 'tone', 'orange'), 3, 0, 3, 2),
    ('AQL_CHART', 'Open findings by priority', jsonb_build_object('entity', 'finding', 'aql', 'isDraft == false AND status IN [open, in_review]', 'chartType', 'bar', 'groupByField', 'priority', 'sortMode', 'label_asc'), 0, 2, 4, 6),
    ('AQL_COUNT', 'Open P0', jsonb_build_object('entity', 'finding', 'aql', 'priority == "P0" AND isDraft == false AND status IN [open, in_review]', 'tone', 'red'), 6, 0, 3, 2),
    ('AQL_COUNT', 'Open P1', jsonb_build_object('entity', 'finding', 'aql', 'priority == "P1" AND isDraft == false AND status IN [open, in_review]', 'tone', 'orange'), 9, 0, 3, 2),
    ('AQL_CHART', 'Findings created per month', jsonb_build_object('entity', 'finding', 'aql', 'isDraft == false', 'chartType', 'bar_stacked', 'groupByField', 'createdAt', 'dateBucket', 'month', 'seriesField', 'priority'), 4, 2, 8, 6),
    ('AQL_CHART', 'Assets by type', jsonb_build_object('entity', 'asset', 'aql', '', 'chartType', 'bar', 'groupByField', 'type', 'topN', 8), 8, 8, 4, 6),
    ('AQL_LIST', 'SLA queue', jsonb_build_object('entity', 'finding', 'aql', 'slaDeadline != null AND isDraft == false AND status IN [open, in_review]', 'sortField', 'slaDeadline', 'sortDir', 'asc', 'limit', 10), 0, 8, 8, 6),
    ('ACTIVE_PROJECTS_LIST', NULL, '{}'::jsonb, 0, 14, 12, 5)
) AS w(type, title, config, pos_x, pos_y, width, height);

-- A project whose only dashboard is still exactly what was generated for it loses it, so that its next visit
-- creates the defaults of its project type. One that was edited, or is used in a presentation, stays.
DELETE FROM dashboard d
WHERE d.level = 'PROJECT' AND NOT d.is_template AND d.name = 'Default'
  AND NOT EXISTS (SELECT 1 FROM dashboard x
                  WHERE x.level = 'PROJECT' AND x.scope_id = d.scope_id AND NOT x.is_template AND x.id <> d.id)
  AND NOT EXISTS (SELECT 1 FROM dashboard_presentation_item p WHERE p.dashboard_id = d.id)
  AND (SELECT count(*) FILTER (WHERE w.type <> 'MONITOR_STATS') FROM dashboard_widget w WHERE w.dashboard_id = d.id) IN (10, 12) -- 10: the earlier seed, without the identity strip
  AND NOT EXISTS (
      SELECT 1 FROM dashboard_widget w
      WHERE w.dashboard_id = d.id
        AND (w.type, w.pos_x, w.pos_y, w.width, w.height, COALESCE(w.title, ''), COALESCE(w.config->>'aql', ''))
            NOT IN (('PROJECT_IDENTITY_STRIP', 0, 0, 12, 2, '', ''), ('PROJECT_INFO_STRIP', 0, 2, 12, 2, '', ''),
                    ('PROJECT_DATE_PROGRESS', 0, 4, 12, 2, '', ''), ('AQL_COUNT', 0, 6, 3, 2, 'Findings', ''),
                    ('AQL_COUNT', 3, 6, 3, 2, 'Assets', ''), ('AQL_COUNT', 6, 6, 3, 2, 'Detections', ''),
                    ('AQL_COUNT', 9, 6, 3, 2, 'New detections', 'status == "new"'), ('MONITOR_STATS', 0, 8, 2, 2, '', ''),
                    ('PROJECT_RULES_LIST', 0, 10, 4, 6, '', ''), ('PROJECT_SCOPE_SUMMARY', 4, 10, 4, 6, '', ''),
                    ('PROJECT_TEAM_LIST', 8, 10, 4, 6, '', ''), ('AQL_LIST', 0, 16, 12, 6, 'Recent findings', 'isDraft == false'),
                    -- the earlier seed
                    ('PROJECT_INFO_STRIP', 0, 0, 12, 2, '', ''), ('PROJECT_DATE_PROGRESS', 0, 2, 12, 2, '', ''),
                    ('AQL_COUNT', 0, 4, 3, 2, 'Findings', ''), ('AQL_COUNT', 3, 4, 3, 2, 'Assets', ''),
                    ('AQL_COUNT', 6, 4, 3, 2, 'Detections', ''), ('AQL_COUNT', 9, 4, 3, 2, 'New detections', 'status == "new"'),
                    ('MONITOR_STATS', 0, 6, 2, 2, '', ''), ('PROJECT_RULES_LIST', 0, 8, 4, 6, '', ''),
                    ('PROJECT_SCOPE_SUMMARY', 4, 8, 4, 6, '', ''), ('PROJECT_TEAM_LIST', 8, 8, 4, 6, '', ''),
                    ('AQL_LIST', 0, 14, 12, 6, 'Recent findings', 'isDraft == false')));

-- The other projects keep theirs and get "Triage" beside them.
WITH added AS (
    INSERT INTO dashboard (level, scope_id, name, is_default)
    SELECT DISTINCT 'PROJECT', d.scope_id, 'Triage', FALSE
    FROM dashboard d
    WHERE d.level = 'PROJECT' AND NOT d.is_template
      AND NOT EXISTS (SELECT 1 FROM dashboard x
                      WHERE x.level = d.level AND x.scope_id = d.scope_id AND NOT x.is_template AND x.name = 'Triage')
    RETURNING id
)
INSERT INTO dashboard_widget (dashboard_id, type, title, config, pos_x, pos_y, width, height)
SELECT added.id, w.type, w.title, w.config, w.pos_x, w.pos_y, w.width, w.height
FROM added
CROSS JOIN (VALUES
    ('AQL_COUNT', 'Untriaged P0', jsonb_build_object('entity', 'detection', 'aql', 'status == "new" AND priority == "P0"', 'tone', 'red'), 0, 0, 3, 2),
    ('AQL_COUNT', 'Untriaged P1', jsonb_build_object('entity', 'detection', 'aql', 'status == "new" AND priority == "P1"', 'tone', 'orange'), 3, 0, 3, 2),
    ('AQL_COUNT', 'Untriaged', jsonb_build_object('entity', 'detection', 'aql', 'status == "new"'), 6, 0, 3, 2),
    ('AQL_COUNT', 'Open findings', jsonb_build_object('entity', 'finding', 'aql', 'isDraft == false AND status IN [open, in_review]'), 9, 0, 3, 2),
    ('AQL_CHART', 'Untriaged by priority', jsonb_build_object('entity', 'detection', 'aql', 'status == "new"', 'chartType', 'bar', 'groupByField', 'priority', 'sortMode', 'label_asc'), 0, 2, 4, 6),
    ('AQL_CHART', 'Detections by status', jsonb_build_object('entity', 'detection', 'aql', '', 'chartType', 'bar', 'groupByField', 'status'), 4, 2, 4, 6),
    ('AQL_CHART', 'Detections by source', jsonb_build_object('entity', 'detection', 'aql', '', 'chartType', 'bar', 'groupByField', 'sourceType', 'topN', 6), 8, 2, 4, 6),
    ('AQL_LIST', 'Triage queue', jsonb_build_object('entity', 'detection', 'aql', 'status == "new"', 'sortField', 'priority', 'sortDir', 'asc', 'limit', 10), 0, 8, 12, 7),
    ('AQL_CHART', 'New per week', jsonb_build_object('entity', 'detection', 'aql', '', 'chartType', 'bar', 'groupByField', 'createdAt', 'dateBucket', 'week'), 0, 15, 8, 5),
    ('AQL_CHART', 'Assets by type', jsonb_build_object('entity', 'asset', 'aql', '', 'chartType', 'bar', 'groupByField', 'type', 'topN', 8), 8, 15, 4, 5)
) AS w(type, title, config, pos_x, pos_y, width, height);
