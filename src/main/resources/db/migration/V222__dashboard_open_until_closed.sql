-- Seeded finding tiles counted isOpen, which drops a finding once its assets are remediated, so they could read
-- 0 while the list showed open findings. Count everything not yet closed instead. Only widgets whose query is
-- exactly a seeded one are changed; queries anyone has edited are left alone.
UPDATE dashboard_widget
SET config = jsonb_set(config, '{aql}',
        to_jsonb(replace(config ->> 'aql', 'isDraft == false AND isOpen == true', 'isDraft == false AND status IN [open, in_review]')))
WHERE config ->> 'aql' IN (
    'priority == "P0" AND isDraft == false AND isOpen == true',
    'priority == "P1" AND isDraft == false AND isOpen == true',
    'priority == "P2" AND isDraft == false AND isOpen == true',
    'priority == "P3" AND isDraft == false AND isOpen == true',
    'slaDeadline != null AND slaDeadline >= now AND slaDeadline <= now+7d AND isDraft == false AND isOpen == true',
    'slaDeadline != null AND slaDeadline < now AND isDraft == false AND isOpen == true',
    'slaDeadline != null AND isDraft == false AND isOpen == true'
);
