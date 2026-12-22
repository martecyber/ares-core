SET search_path TO ares, public;

-- The due date is now filled when a finding is created. Older findings left it empty and had their deadline worked
-- out on read, so the lists showed "—" for findings the dashboards counted as past their SLA. Store the date those
-- dashboards were already using (publication date, or creation for drafts), so no deadline moves.
ALTER TABLE finding ADD COLUMN due_date_manual BOOLEAN NOT NULL DEFAULT FALSE;

-- every date stored so far was typed by a person
UPDATE finding SET due_date_manual = TRUE WHERE due_date IS NOT NULL;

UPDATE finding f
SET due_date = COALESCE(f.reported_at, f.created_at)::date + sla.days
FROM (
    SELECT f2.id,
           COALESCE((o.settings -> 'sla' ->> f2.severity)::int,
               CASE f2.severity WHEN 'critical' THEN 7 WHEN 'high' THEN 30 WHEN 'medium' THEN 90 WHEN 'low' THEN 180 ELSE 0 END) AS days
    FROM finding f2
    JOIN project p ON p.id = f2.project_id
    JOIN organization o ON o.id = p.organization_id
    WHERE f2.due_date IS NULL AND f2.severity IS NOT NULL
) sla
WHERE f.id = sla.id AND sla.days > 0;
