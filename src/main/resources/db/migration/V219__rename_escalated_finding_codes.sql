-- Findings created by escalating a detection were coded ENG-{project id}-{n} instead of using
-- their project's code. Give them a regular code and keep the old one in the history.
-- They get the next free number after the project's findings. No iteration is made up for the
-- ones that never had a label.
CREATE TEMP TABLE finding_rename ON COMMIT DROP AS
WITH affected AS (
    SELECT f.id, f.code AS old_code, f.created_at,
           p.code || '-' || COALESCE(f.iteration_label || '-', '') AS prefix
    FROM ares.finding f
    JOIN ares.project p ON p.id = f.project_id
    WHERE f.code ~ ('^ENG-' || f.project_id || '-[0-9]+$')
      AND p.code IS NOT NULL
      AND NOT starts_with(f.code, p.code || '-')
),
used AS (
    SELECT code FROM ares.finding WHERE code IS NOT NULL
    UNION ALL
    SELECT code FROM ares.finding_code_history
),
highest AS (
    SELECT a.prefix,
           COALESCE(max(substr(u.code, length(a.prefix) + 1)::bigint), 0) AS n
    FROM (SELECT DISTINCT prefix FROM affected) a
    LEFT JOIN used u ON starts_with(u.code, a.prefix)
                    AND substr(u.code, length(a.prefix) + 1) ~ '^[0-9]+$'
    GROUP BY a.prefix
)
SELECT a.id, a.old_code,
       a.prefix || (h.n + row_number() OVER (PARTITION BY a.prefix ORDER BY a.created_at, a.id)) AS new_code
FROM affected a
JOIN highest h ON h.prefix = a.prefix;

INSERT INTO ares.finding_code_history (finding_id, code)
SELECT id, old_code FROM finding_rename;

UPDATE ares.finding f
SET code = r.new_code, updated_at = now()
FROM finding_rename r
WHERE f.id = r.id;

UPDATE ares.affection a
SET code = sub.code, updated_at = now()
FROM (
    SELECT a2.id,
           r.new_code || '-' || row_number() OVER (PARTITION BY a2.finding_id ORDER BY a2.created_at, a2.id) AS code
    FROM ares.affection a2
    JOIN finding_rename r ON r.id = a2.finding_id
) sub
WHERE a.id = sub.id;
