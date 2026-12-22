-- Finding rank is P0-P4 everywhere a user reads it. Rename the tiles that default dashboards were
-- seeded with; a tile is touched only if it still has both the seeded title and the matching query.
UPDATE dashboard_widget w
SET title = v.new_title
FROM (VALUES
    ('Critical findings', 'P0 findings', 'P0'),
    ('High findings',     'P1 findings', 'P1'),
    ('Medium findings',   'P2 findings', 'P2'),
    ('Low findings',      'P3 findings', 'P3')
) AS v(old_title, new_title, priority)
WHERE w.title = v.old_title
  AND w.config ->> 'aql' LIKE '%priority == "' || v.priority || '"%';
