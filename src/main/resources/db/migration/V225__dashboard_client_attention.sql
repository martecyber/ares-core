SET search_path TO ares, public;

-- Put the cross-client "needs attention" widget at the top of existing platform dashboards that show the
-- organizations carousel. It can be moved or removed like any other widget.
CREATE TEMP TABLE platform_home ON COMMIT DROP AS
SELECT DISTINCT d.id FROM dashboard d JOIN dashboard_widget w ON w.dashboard_id = d.id
WHERE d.level = 'PLATFORM' AND w.type = 'ORG_CAROUSEL';

UPDATE dashboard_widget SET pos_y = pos_y + 7 WHERE dashboard_id IN (SELECT id FROM platform_home);

INSERT INTO dashboard_widget (dashboard_id, type, config, pos_x, pos_y, width, height)
SELECT id, 'CLIENT_ATTENTION', '{}', 0, 0, 12, 7 FROM platform_home;
