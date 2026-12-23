package com.martecyber.ares.dashboards;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.dashboards.dto.DashboardDtos.*;
import com.martecyber.ares.dashboards.dto.DashboardPresentationDtos.DashboardBrowseEntry;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** REST surface for the dashboards remodel — 3-level (platform/organization/project) editable
 *  widget dashboards. Role gate here is deliberately permissive (every authenticated role reaches
 *  every method); the real per-scope view/edit distinction is enforced inside {@link
 *  DashboardService} (staff-only for PLATFORM, org/project-membership + CLIENT_ADMIN-or-staff for
 *  edits otherwise) since it depends on which scope a given dashboard belongs to, not just the
 *  caller's role. */
@Tag(name = "Dashboards")
@RestController
@RequestMapping("/api/v1/dashboards")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','CLIENT_USER','CLIENT_ADMIN')")
public class DashboardController {

    private final DashboardService service;

    private final DashboardAttentionService attention;

    public DashboardController(DashboardService service,
                              DashboardAttentionService attention) {
        this.attention = attention;
        this.service = service;
    }

    @Operation(summary = "List dashboards", operationId = "listDashboards")
    @GetMapping
    public List<DashboardSummary> list(@RequestParam DashboardLevel level, @RequestParam(required = false) Long scopeId) {
        return service.list(level, scopeId);
    }

    @Operation(summary = "Get dashboard", operationId = "getDashboard")
    @GetMapping("/{dashboardId}")
    public DashboardDto get(@PathVariable("dashboardId") Long id) {
        return service.get(id);
    }

    /** Source for the "add a dashboard to this presentation" picker — spans every level, so
     *  staff-only (there's no client-facing use for browsing dashboards platform-wide). */
    @Operation(summary = "Browse (dashboard)", operationId = "browseDashboard")
    @GetMapping("/browse")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<DashboardBrowseEntry> browse(@RequestParam(required = false) String q) {
        return service.browseDashboards(q);
    }

    /** Split from the old whole-dashboard bulk endpoint — see {@link DashboardService#getWidgetData}
     *  — so the frontend can fetch each widget's data independently (one slow widget no longer
     *  blocks/times out the rest of the dashboard). Returns 204 when the widget's type has no
     *  server-computed data (a "bespoke" widget that fetches its own data client-side). */
    @Operation(summary = "Widget data (dashboard)", operationId = "widgetDataDashboard")
    @GetMapping("/{dashboardId}/widgets/{widgetId}/data")
    public ResponseEntity<Object> widgetData(@PathVariable("dashboardId") Long id, @PathVariable Long widgetId) {
        Object data = service.getWidgetData(id, widgetId);
        return data != null ? ResponseEntity.ok(data) : ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create dashboard", operationId = "createDashboard")
    @PostMapping
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public DashboardSummary create(@Valid @RequestBody CreateDashboardRequest req) {
        return service.create(req);
    }

    /** KB-managed, reusable widget layouts, browsable/creatable by level — staff-only, same bar
     *  as {@link #browse}. Editing a template's widgets goes through the generic {@code
     *  GET/PUT /{id}}, {@code PUT /{id}/widgets} below (a template is a Dashboard row). */
    @Operation(summary = "List templates", operationId = "listTemplates")
    @GetMapping("/templates")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<DashboardSummary> listTemplates(@RequestParam DashboardLevel level) {
        return service.listTemplates(level);
    }

    @Operation(summary = "Untriaged urgent detections per project", operationId = "attentionDetections")
    @GetMapping("/attention/detections")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<DashboardAttentionService.UntriagedRow> attentionDetections() {
        return attention.untriaged();
    }

    @Operation(summary = "Overdue, ending and unapproved projects", operationId = "attentionDeadlines")
    @GetMapping("/attention/deadlines")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<DashboardAttentionService.DeadlineRow> attentionDeadlines() {
        return attention.deadlines();
    }

    @Operation(summary = "List template defaults", operationId = "listTemplateDefaults")
    @GetMapping("/template-defaults")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<TemplateDefaultDto> listTemplateDefaults(@RequestParam DashboardLevel level) {
        return service.listTemplateDefaults(level);
    }

    @Operation(summary = "Set template defaults", operationId = "setTemplateDefaults")
    @PutMapping("/templates/{templateId}/defaults")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<Void> setTemplateDefaults(@PathVariable Long templateId,
                                                    @Valid @RequestBody SetTemplateDefaultsRequest req) {
        service.setTemplateDefaults(templateId, req);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Create template", operationId = "createTemplate")
    @PostMapping("/templates")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public DashboardSummary createTemplate(@Valid @RequestBody CreateDashboardTemplateRequest req) {
        return service.createTemplate(req.level(), req.name(), req.description());
    }

    /** Instantiates a real dashboard at {@code req.scopeId()} from a template's current widgets —
     *  same edit-access bar as {@link #create} for that real scope (not staff-only: any operator/
     *  client-admin who could create a blank dashboard there can start one from a template too). */
    @Operation(summary = "Create from template", operationId = "createFromTemplate")
    @PostMapping("/from-template/{templateId}")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public DashboardSummary createFromTemplate(@PathVariable Long templateId, @Valid @RequestBody CreateFromTemplateRequest req) {
        return service.createFromTemplate(templateId, req.scopeId(), req.name());
    }

    /** Snapshots dashboard {@code id}'s current widgets into a brand-new template — the reverse of
     *  {@link #createFromTemplate}. Staff-only, same bar as every other template write; the source
     *  dashboard itself is untouched. */
    @Operation(summary = "Save as template", operationId = "saveAsTemplate")
    @PostMapping("/{dashboardId}/save-as-template")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public DashboardSummary saveAsTemplate(@PathVariable("dashboardId") Long id,
                                           @RequestParam(defaultValue = "false") boolean overwrite,
                                           @Valid @RequestBody SaveAsTemplateRequest req) {
        return service.createTemplateFromDashboard(id, req.name(), req.description(), overwrite);
    }

    @Operation(summary = "Update dashboard", operationId = "updateDashboard")
    @PutMapping("/{dashboardId}")
    public DashboardSummary update(@PathVariable("dashboardId") Long id, @Valid @RequestBody UpdateDashboardRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete dashboard", operationId = "deleteDashboard")
    @DeleteMapping("/{dashboardId}")
    public ResponseEntity<Void> delete(@PathVariable("dashboardId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Save widgets (dashboard)", operationId = "saveWidgetsDashboard")
    @PutMapping("/{dashboardId}/widgets")
    public ResponseEntity<Void> saveWidgets(@PathVariable("dashboardId") Long id, @Valid @RequestBody SaveWidgetsRequest req) {
        service.saveWidgets(id, req);
        return ResponseEntity.noContent().build();
    }
}
