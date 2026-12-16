-- Read-only. Lists codes that do not fit section 2 ("Identifiers") of docs/API_CONVENTIONS.md.
-- Assumes the canonical organization prefix is upper(slug), hyphens included.
--
-- psql -v ON_ERROR_STOP=1 -f scripts/check-codes.sql <connection>
BEGIN TRANSACTION ISOLATION LEVEL REPEATABLE READ READ ONLY;

\echo '== Rows checked'
SELECT (SELECT count(*) FROM ares.organization) AS organizations,
       (SELECT count(*) FROM ares.project)      AS projects,
       (SELECT count(*) FROM ares.finding)      AS findings,
       (SELECT count(*) FROM ares.affection)    AS affections,
       (SELECT count(*) FROM ares.asset)        AS assets;

\echo '== Problems by kind'
WITH org AS (
    SELECT id, slug,
           upper(slug) || '-' AS prefix,
           upper(regexp_replace(slug, '[^A-Za-z0-9]', '', 'g')) || '-' AS stripped_prefix
    FROM ares.organization
),
prj AS (
    SELECT p.id, p.code, o.prefix, o.stripped_prefix,
           substr(p.code, length(CASE WHEN starts_with(p.code, o.prefix) THEN o.prefix
                                      ELSE o.stripped_prefix END) + 1) AS suffix
    FROM ares.project p JOIN org o ON o.id = p.organization_id
),
fnd AS (
    SELECT f.id, f.code, f.is_draft, p.code AS project_code,
           substr(f.code, length(p.code) + 2) AS suffix
    FROM ares.finding f JOIN ares.project p ON p.id = f.project_id
),
issues (entity, problem, id, code, expected) AS (
    SELECT 'organization', 'slug not usable in a path', id, slug, 'lowercase words joined by "-", not "new", not only digits'
    FROM org WHERE slug !~ '^[a-z0-9]+(-[a-z0-9]+)*$' OR slug = 'new' OR slug ~ '^[0-9]+$'

    UNION ALL
    SELECT 'project', 'no code', id, NULL, NULL FROM prj WHERE code IS NULL
    UNION ALL
    SELECT 'project', 'prefix without the slug hyphens', id, code, prefix || suffix
    FROM prj WHERE NOT starts_with(code, prefix) AND starts_with(code, stripped_prefix)
    UNION ALL
    SELECT 'project', 'does not start with the organization prefix', id, code, prefix || '...'
    FROM prj WHERE NOT starts_with(code, prefix) AND NOT starts_with(code, stripped_prefix)
    UNION ALL
    SELECT 'project', 'suffix not usable in a path', id, code, 'letters, digits, "-" and "_", not only digits'
    FROM prj WHERE (starts_with(code, prefix) OR starts_with(code, stripped_prefix))
               AND (suffix !~ '^[A-Za-z0-9_-]+$' OR suffix ~ '^[0-9]+$' OR lower(suffix) = 'new')
    UNION ALL
    SELECT 'project', 'same code ignoring case', id, code, NULL
    FROM prj WHERE lower(code) IN (SELECT lower(code) FROM prj GROUP BY 1 HAVING count(*) > 1)

    UNION ALL
    SELECT 'finding', 'no code', id, NULL, NULL FROM fnd WHERE code IS NULL
    UNION ALL
    SELECT 'finding', 'does not start with its project code', id, code, project_code || '-...'
    FROM fnd WHERE NOT starts_with(code, project_code || '-')
    UNION ALL
    SELECT 'finding', 'published with a temporary code', id, code, project_code || '-...'
    FROM fnd WHERE NOT is_draft AND code ~ '-TEMP-[0-9]+$'
    UNION ALL
    SELECT 'finding', 'unexpected suffix', id, code, project_code || '-[iteration-]n'
    FROM fnd WHERE starts_with(code, project_code || '-')
               AND suffix !~ '^([0-9]{2}(-(W|BW|Q|S)?[0-9]+)?-)?(TEMP-)?[0-9]+$'
    UNION ALL
    SELECT 'finding', 'same code ignoring case', id, code, NULL
    FROM fnd WHERE lower(code) IN (SELECT lower(code) FROM fnd GROUP BY 1 HAVING count(*) > 1)

    UNION ALL
    SELECT 'affection', 'does not extend its finding code', a.id, a.code, f.code || '-n'
    FROM ares.affection a JOIN ares.finding f ON f.id = a.finding_id
    WHERE f.code IS NOT NULL
      AND NOT (starts_with(a.code, f.code || '-') AND substr(a.code, length(f.code) + 2) ~ '^[0-9]+$')

    UNION ALL
    SELECT 'asset', 'does not follow prefix-type-number', a.id, a.code, o.prefix || 'TYPE-n'
    FROM ares.asset a JOIN org o ON o.id = a.organization_id
    WHERE NOT (starts_with(a.code, o.prefix) AND substr(a.code, length(o.prefix) + 1) ~ '^[A-Z0-9]+-[0-9]+$')
    UNION ALL
    SELECT 'asset', 'duplicated inside the organization', id, code, NULL
    FROM ares.asset
    WHERE (organization_id, lower(code)) IN
          (SELECT organization_id, lower(code) FROM ares.asset GROUP BY 1, 2 HAVING count(*) > 1)
)
SELECT entity, problem, count(*) FROM issues GROUP BY 1, 2 ORDER BY 1, 2;

\echo '== Detail (first 20 of each kind)'
WITH org AS (
    SELECT id, slug,
           upper(slug) || '-' AS prefix,
           upper(regexp_replace(slug, '[^A-Za-z0-9]', '', 'g')) || '-' AS stripped_prefix
    FROM ares.organization
),
prj AS (
    SELECT p.id, p.code, o.prefix, o.stripped_prefix,
           substr(p.code, length(CASE WHEN starts_with(p.code, o.prefix) THEN o.prefix
                                      ELSE o.stripped_prefix END) + 1) AS suffix
    FROM ares.project p JOIN org o ON o.id = p.organization_id
),
fnd AS (
    SELECT f.id, f.code, f.is_draft, p.code AS project_code,
           substr(f.code, length(p.code) + 2) AS suffix
    FROM ares.finding f JOIN ares.project p ON p.id = f.project_id
),
issues (entity, problem, id, code, expected) AS (
    SELECT 'organization', 'slug not usable in a path', id, slug, 'lowercase words joined by "-", not "new", not only digits'
    FROM org WHERE slug !~ '^[a-z0-9]+(-[a-z0-9]+)*$' OR slug = 'new' OR slug ~ '^[0-9]+$'

    UNION ALL
    SELECT 'project', 'no code', id, NULL, NULL FROM prj WHERE code IS NULL
    UNION ALL
    SELECT 'project', 'prefix without the slug hyphens', id, code, prefix || suffix
    FROM prj WHERE NOT starts_with(code, prefix) AND starts_with(code, stripped_prefix)
    UNION ALL
    SELECT 'project', 'does not start with the organization prefix', id, code, prefix || '...'
    FROM prj WHERE NOT starts_with(code, prefix) AND NOT starts_with(code, stripped_prefix)
    UNION ALL
    SELECT 'project', 'suffix not usable in a path', id, code, 'letters, digits, "-" and "_", not only digits'
    FROM prj WHERE (starts_with(code, prefix) OR starts_with(code, stripped_prefix))
               AND (suffix !~ '^[A-Za-z0-9_-]+$' OR suffix ~ '^[0-9]+$' OR lower(suffix) = 'new')
    UNION ALL
    SELECT 'project', 'same code ignoring case', id, code, NULL
    FROM prj WHERE lower(code) IN (SELECT lower(code) FROM prj GROUP BY 1 HAVING count(*) > 1)

    UNION ALL
    SELECT 'finding', 'no code', id, NULL, NULL FROM fnd WHERE code IS NULL
    UNION ALL
    SELECT 'finding', 'does not start with its project code', id, code, project_code || '-...'
    FROM fnd WHERE NOT starts_with(code, project_code || '-')
    UNION ALL
    SELECT 'finding', 'published with a temporary code', id, code, project_code || '-...'
    FROM fnd WHERE NOT is_draft AND code ~ '-TEMP-[0-9]+$'
    UNION ALL
    SELECT 'finding', 'unexpected suffix', id, code, project_code || '-[iteration-]n'
    FROM fnd WHERE starts_with(code, project_code || '-')
               AND suffix !~ '^([0-9]{2}(-(W|BW|Q|S)?[0-9]+)?-)?(TEMP-)?[0-9]+$'
    UNION ALL
    SELECT 'finding', 'same code ignoring case', id, code, NULL
    FROM fnd WHERE lower(code) IN (SELECT lower(code) FROM fnd GROUP BY 1 HAVING count(*) > 1)

    UNION ALL
    SELECT 'affection', 'does not extend its finding code', a.id, a.code, f.code || '-n'
    FROM ares.affection a JOIN ares.finding f ON f.id = a.finding_id
    WHERE f.code IS NOT NULL
      AND NOT (starts_with(a.code, f.code || '-') AND substr(a.code, length(f.code) + 2) ~ '^[0-9]+$')

    UNION ALL
    SELECT 'asset', 'does not follow prefix-type-number', a.id, a.code, o.prefix || 'TYPE-n'
    FROM ares.asset a JOIN org o ON o.id = a.organization_id
    WHERE NOT (starts_with(a.code, o.prefix) AND substr(a.code, length(o.prefix) + 1) ~ '^[A-Z0-9]+-[0-9]+$')
    UNION ALL
    SELECT 'asset', 'duplicated inside the organization', id, code, NULL
    FROM ares.asset
    WHERE (organization_id, lower(code)) IN
          (SELECT organization_id, lower(code) FROM ares.asset GROUP BY 1, 2 HAVING count(*) > 1)
),
ranked AS (SELECT *, row_number() OVER (PARTITION BY entity, problem ORDER BY id) AS n FROM issues)
SELECT entity, problem, id, code, expected FROM ranked WHERE n <= 20 ORDER BY 1, 2, 3;

ROLLBACK;
