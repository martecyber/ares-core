SET search_path TO ares, public;

-- The example "report a finding by email" template (V175) still told clients "SEVERITY: CRITICAL". Finding rank
-- reads as P0-P4: relabel it and drop the label overrides so the defaults apply. Only the example whose colours
-- and labels are still exactly as shipped is touched.
UPDATE email_template
SET html_content = replace(replace(html_content,
        'SEVERITY: {{finding.severityLabel}}', 'PRIORITY: {{finding.severityLabel}}'),
        'font-weight: bold;">Severity</td>', 'font-weight: bold;">Priority</td>'),
    priority_colors = '{"critical":{"color":"#ef4444"},"high":{"color":"#f97316"},"medium":{"color":"#ca8a04"},"low":{"color":"#16a34a"},"info":{"color":"#3b82f6"}}'::jsonb,
    updated_at = NOW()
WHERE name = 'Finding report (example)'
  AND priority_colors = '{"critical":{"label":"CRITICAL","color":"#ef4444"},"high":{"label":"HIGH","color":"#f97316"},"medium":{"label":"MEDIUM","color":"#ca8a04"},"low":{"label":"LOW","color":"#16a34a"},"info":{"label":"INFORMATIONAL","color":"#3b82f6"}}'::jsonb;
