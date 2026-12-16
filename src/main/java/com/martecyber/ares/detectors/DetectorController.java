package com.martecyber.ares.detectors;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Detections")
@RestController
@RequestMapping("/api/v1/detector-tools")
public class DetectorController {

    private final DetectorService service;

    public DetectorController(DetectorService service) {
        this.service = service;
    }

    @Operation(summary = "List tools (detector)", operationId = "listToolsDetector")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<DetectorToolResponse> listTools(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.listTools(page, size), DetectorToolResponse::of);
    }

    @Operation(summary = "Get tool (detector)", operationId = "getToolDetector")
    @GetMapping("/{detectorToolId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public DetectorToolResponse getTool(@PathVariable("detectorToolId") Long id) {
        return DetectorToolResponse.of(service.getTool(id));
    }

    @Operation(summary = "Create tool (detector)", operationId = "createToolDetector")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<DetectorToolResponse> createTool(@Valid @RequestBody CreateToolRequest req) {
        DetectorTool created = service.createTool(req.name(), req.description());
        return ResponseEntity.created(URI.create("/api/v1/detector-tools/" + created.getId())).body(DetectorToolResponse.of(created));
    }

    @Operation(summary = "Delete tool (detector)", operationId = "deleteToolDetector")
    @DeleteMapping("/{detectorToolId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deleteTool(@PathVariable("detectorToolId") Long id) {
        service.deleteTool(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List plugins (detector)", operationId = "listPluginsDetector")
    @GetMapping("/{toolId}/plugins")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<DetectorPluginResponse> listPlugins(
        @PathVariable Long toolId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(service.listPlugins(toolId, page, size), DetectorPluginResponse::of);
    }

    @Operation(summary = "Create plugin (detector)", operationId = "createPluginDetector")
    @PostMapping("/{toolId}/plugins")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<DetectorPluginResponse> createPlugin(@PathVariable Long toolId, @Valid @RequestBody CreatePluginRequest req) {
        DetectorPlugin created = service.createPlugin(toolId, req.code());
        return ResponseEntity.created(URI.create("/api/v1/detector-tools/" + toolId + "/plugins/" + created.getId())).body(DetectorPluginResponse.of(created));
    }

    @Operation(summary = "Delete plugin (detector)", operationId = "deletePluginDetector")
    @DeleteMapping("/{toolId}/plugins/{pluginId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deletePlugin(@PathVariable Long toolId, @PathVariable Long pluginId) {
        service.deletePlugin(pluginId);
        return ResponseEntity.noContent().build();
    }

    record CreateToolRequest(@NotBlank String name, String description) {}
    record CreatePluginRequest(@NotBlank String code) {}
}
