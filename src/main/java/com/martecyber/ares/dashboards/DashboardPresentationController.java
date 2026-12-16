package com.martecyber.ares.dashboards;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.dashboards.dto.DashboardPresentationDtos.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** SOC-screen dashboard presentations — entirely staff-only (no client-facing use case at all),
 *  so unlike {@link DashboardController} the role gate lives fully at the class level here. */
@Tag(name = "Dashboards")
@RestController
@RequestMapping("/api/v1/dashboard-presentations")
@PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
public class DashboardPresentationController {

    private final DashboardPresentationService service;

    public DashboardPresentationController(DashboardPresentationService service) {
        this.service = service;
    }

    @Operation(summary = "List dashboard presentations", operationId = "listDashboardPresentations")
    @GetMapping
    public List<PresentationSummary> list() {
        return service.list();
    }

    @Operation(summary = "Get dashboard presentation", operationId = "getDashboardPresentation")
    @GetMapping("/{dashboardPresentationId}")
    public PresentationDto get(@PathVariable("dashboardPresentationId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create dashboard presentation", operationId = "createDashboardPresentation")
    @PostMapping
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public PresentationSummary create(@Valid @RequestBody CreatePresentationRequest req) {
        return service.create(req);
    }

    @Operation(summary = "Update dashboard presentation", operationId = "updateDashboardPresentation")
    @PutMapping("/{dashboardPresentationId}")
    public PresentationSummary update(@PathVariable("dashboardPresentationId") Long id, @Valid @RequestBody UpdatePresentationRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete dashboard presentation", operationId = "deleteDashboardPresentation")
    @DeleteMapping("/{dashboardPresentationId}")
    public ResponseEntity<Void> delete(@PathVariable("dashboardPresentationId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Save items (dashboard presentation)", operationId = "saveItemsDashboardPresentation")
    @PutMapping("/{dashboardPresentationId}/items")
    public ResponseEntity<Void> saveItems(@PathVariable("dashboardPresentationId") Long id, @Valid @RequestBody SavePresentationItemsRequest req) {
        service.saveItems(id, req);
        return ResponseEntity.noContent().build();
    }
}
