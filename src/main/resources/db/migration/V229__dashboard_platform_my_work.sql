SET search_path TO ares, public;

-- The platform overview keeps "Needs attention" and the organizations and gains "Project deadlines"; the
-- personal schedule and continuous projects get a "My work" dashboard. An overview is rearranged only if it still has exactly the seeded widgets
-- in their seeded places; one somebody arranged is left alone.
CREATE TEMP TABLE untouched ON COMMIT DROP AS
SELECT d.id
FROM dashboard d
JOIN dashboard_widget w ON w.dashboard_id = d.id
WHERE d.level = 'PLATFORM' AND NOT d.is_template
GROUP BY d.id
HAVING count(*) = 4 AND count(*) FILTER (WHERE (w.type, w.pos_x, w.pos_y, w.width, w.height) IN (
    ('CLIENT_ATTENTION', 0, 0, 12, 7), ('ORG_CAROUSEL', 0, 7, 12, 9),
    ('SCHEDULE_CALENDAR', 0, 16, 8, 12), ('CONTINUOUS_PROJECTS', 8, 16, 4, 12))) = 4;

WITH added AS (
    INSERT INTO dashboard (level, scope_id, name, is_default)
    SELECT 'PLATFORM', NULL, 'My work', FALSE
    WHERE EXISTS (SELECT 1 FROM dashboard WHERE level = 'PLATFORM' AND NOT is_template)
      AND NOT EXISTS (SELECT 1 FROM dashboard WHERE level = 'PLATFORM' AND NOT is_template AND name = 'My work')
    RETURNING id
)
INSERT INTO dashboard_widget (dashboard_id, type, config, pos_x, pos_y, width, height)
SELECT added.id, w.type, '{}'::jsonb, w.pos_x, 0, w.width, 12
FROM added
CROSS JOIN (VALUES ('SCHEDULE_CALENDAR', 0, 8), ('CONTINUOUS_PROJECTS', 8, 4)) AS w(type, pos_x, width);

DELETE FROM dashboard_widget
WHERE dashboard_id IN (SELECT id FROM untouched) AND type IN ('SCHEDULE_CALENDAR', 'CONTINUOUS_PROJECTS');
UPDATE dashboard_widget SET height = 6
WHERE dashboard_id IN (SELECT id FROM untouched) AND type = 'CLIENT_ATTENTION';
UPDATE dashboard_widget SET pos_x = 5, pos_y = 6, width = 7, height = 7
WHERE dashboard_id IN (SELECT id FROM untouched) AND type = 'ORG_CAROUSEL';
INSERT INTO dashboard_widget (dashboard_id, type, config, pos_x, pos_y, width, height)
SELECT id, 'PROJECT_DEADLINES', '{}'::jsonb, 0, 6, 5, 7 FROM untouched;
