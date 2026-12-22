SET search_path TO ares, public;

-- Project dashboards still on the old default sizes: the counters did not fill their slot (gaps between
-- them) and the rules/scope/team row was too short for its lists. Resized widgets are left alone.
UPDATE dashboard_widget w SET width = 3
FROM dashboard d
WHERE d.id = w.dashboard_id AND d.level = 'PROJECT'
  AND w.type = 'AQL_COUNT' AND w.width = 2 AND w.pos_x IN (0, 3, 6, 9);

CREATE TEMP TABLE short_row ON COMMIT DROP AS
SELECT d.id, MIN(w.pos_y) AS pos_y FROM dashboard d JOIN dashboard_widget w ON w.dashboard_id = d.id
WHERE d.level = 'PROJECT' AND w.width = 4 AND w.height = 4
  AND (w.type, w.pos_x) IN (('PROJECT_RULES_LIST', 0), ('PROJECT_SCOPE_SUMMARY', 4), ('PROJECT_TEAM_LIST', 8))
GROUP BY d.id HAVING COUNT(*) = 3 AND MIN(w.pos_y) = MAX(w.pos_y);

UPDATE dashboard_widget w SET pos_y = w.pos_y + 2 FROM short_row r
WHERE w.dashboard_id = r.id AND w.pos_y >= r.pos_y + 4;

UPDATE dashboard_widget w SET height = 6 FROM short_row r
WHERE w.dashboard_id = r.id AND w.pos_y = r.pos_y AND w.height = 4
  AND w.type IN ('PROJECT_RULES_LIST', 'PROJECT_SCOPE_SUMMARY', 'PROJECT_TEAM_LIST');
