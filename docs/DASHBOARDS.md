# Dashboards

A dashboard is a grid of widgets for one scope: the platform, an organization or a project. A scope gets its
dashboards on first access, as copies of the templates declared as defaults for it. After that they are its own:
changing a template does not change existing dashboards, and a deleted dashboard is not recreated unless the
scope has none left.

## Defaults

`dashboard_template_default` says which templates a new scope starts with, and which one opens first. Platform and
organization templates are either a default or not. Project templates are assigned by project type:

- A project takes the templates of its type, or of the closest parent type that has any (`BH_H1` → `BH`).
- If neither has one, it takes those assigned to no type ("Any other type").
- If nothing matches, it gets one empty dashboard named `Default`.

Staff manage this in Knowledge Base → Dashboard Templates, or through the API:

| Method and path | Purpose |
|---|---|
| `GET /api/v1/dashboards/template-defaults?level=` | What each template of a level is a default for |
| `PUT /api/v1/dashboards/templates/{templateId}/defaults` | Replace it: `{"defaults":[{"projectType":"ASSESS","primary":true}]}` |

## Shipped dashboards

| Template | Level | Default for | Opens first |
|---|---|---|---|
| Overview, My work | Platform | platform | Overview |
| Overview, Exposure | Organization | organizations | Overview |
| Assessment | Project | `ASSESS` | yes |
| Monitoring | Project | `MONITOR` | yes |
| Overview | Project | any other type | yes |
| Triage | Project | `ASSESS`, `MONITOR`, any other type | no |

The bug hunting plugin adds `Bug bounty` for `BH`.

## Definition files

Core's definitions are in `src/main/resources/dashboards/*.json`; a plugin ships its own in `dashboards/*.json`
inside its JAR.

```json
{
  "key": "project-triage",
  "version": 1,
  "level": "PROJECT",
  "name": "Triage",
  "description": "What has arrived and nobody has looked at yet",
  "defaultFor": [{ "projectType": "ASSESS", "primary": false }],
  "widgets": [
    { "type": "AQL_COUNT", "title": "Untriaged", "x": 0, "y": 0, "w": 3, "h": 2,
      "config": { "entity": "detection", "aql": "status == \"new\"" } }
  ]
}
```

`DashboardDefinitionImporter` turns each into a template once, and records it in `dashboard_template_import` under
`<source>:<key>` (`source` is `core` or the plugin id):

- An edited or deleted template is left as it is on later starts.
- A higher `version` replaces the widgets of a template nobody has changed. It does not change name, description or
  defaults.
- `primary` is ignored if that level and type already have a primary template.
- A definition with a widget type not allowed at its level is rejected. A plugin's broken definition is logged and
  skipped; it does not stop the plugin.
- `projectType` is a type code. Omit it for "any other type" and for platform and organization definitions. An
  unknown code skips that assignment.

## Widgets

| Levels | Types |
|---|---|
| Organization, project | `AQL_COUNT`, `AQL_CHART`, `AQL_LIST` |
| Platform | `CLIENT_ATTENTION`, `PROJECT_DEADLINES`, `ORG_CAROUSEL`, `SCHEDULE_CALENDAR`, `CONTINUOUS_PROJECTS` |
| Organization | `ORG_INFO_STRIP`, `ACTIVE_PROJECTS_LIST` |
| Project | `PROJECT_IDENTITY_STRIP`, `PROJECT_INFO_STRIP`, `PROJECT_DATE_PROGRESS`, `MONITOR_STATS`, `PROJECT_RULES_LIST`, `PROJECT_SCOPE_SUMMARY`, `PROJECT_TEAM_LIST` |

`AQL_COUNT` takes an optional `config.tone` (`red` or `orange`), applied while the count is above zero.

Date buckets in charts are cut in UTC.

Two staff-only endpoints feed the platform widgets, limited to the organizations the caller can see:

- `GET /api/v1/dashboards/attention/detections`: untriaged P0 and P1 detections per project.
- `GET /api/v1/dashboards/attention/deadlines`: projects overdue, awaiting iteration approval, or ending within 14
  days.

## Upgrade (V227–V230)

- `V227` adds `Exposure` to organizations that already have dashboards and `Triage` to projects. A project whose
  only dashboard is a never-edited, generated `Default` (and is in no presentation) **has it deleted**, so that it
  is recreated from its type's defaults. Back up the database before upgrading.
- `V228` adds the tone to the existing generated count tiles.
- `V229` splits an unarranged platform dashboard into the overview and `My work`.
- `V230` creates the template default tables.
