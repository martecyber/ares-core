SET search_path TO ares, public;

-- Colour the count tiles that default dashboards were seeded with, once they are above zero. A tile is touched
-- only if it still has both the seeded title and the matching query, and no tone of its own.
UPDATE dashboard_widget w
SET config = w.config || jsonb_build_object('tone', v.tone)
FROM (VALUES
    ('P0 findings',   'priority == "P0"',        'red'),
    ('P1 findings',   'priority == "P1"',        'orange'),
    ('Due in 7 days', 'slaDeadline <= now+7d',   'orange'),
    ('SLA exceeded',  'slaDeadline < now AND',   'red')
) AS v(title, query, tone)
WHERE w.type = 'AQL_COUNT' AND w.title = v.title
  AND w.config ->> 'aql' LIKE '%' || v.query || '%'
  AND NOT w.config ? 'tone';
