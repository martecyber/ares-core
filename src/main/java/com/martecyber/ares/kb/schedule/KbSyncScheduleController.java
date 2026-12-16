package com.martecyber.ares.kb.schedule;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/schedules")
@PreAuthorize("hasRole('MSSP_ADMIN')")
public class KbSyncScheduleController {

    private final KbSyncScheduleService service;

    public KbSyncScheduleController(KbSyncScheduleService service) {
        this.service = service;
    }

    @Operation(summary = "List kb sync schedules", operationId = "listKbSyncSchedules")
    @GetMapping
    public List<KbSyncScheduleDto> list(@RequestParam String type) {
        return service.list(type);
    }

    @Operation(summary = "Create kb sync schedule", operationId = "createKbSyncSchedule")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public KbSyncScheduleDto create(@Valid @RequestBody CreateRequest req) {
        return service.create(req.syncType(), req.cronExpression());
    }

    @Operation(summary = "Set enabled (kb sync schedule)", operationId = "setEnabledKbSyncSchedule")
    @PatchMapping("/{scheduleId}")
    public KbSyncScheduleDto setEnabled(@PathVariable("scheduleId") Long id, @Valid @RequestBody EnabledRequest body) {
        return service.setEnabled(id, body.enabled());
    }

    @Operation(summary = "Delete kb sync schedule", operationId = "deleteKbSyncSchedule")
    @DeleteMapping("/{scheduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("scheduleId") Long id) {
        service.delete(id);
    }

    public record CreateRequest(@NotBlank String syncType, @NotBlank String cronExpression) {}

    public record EnabledRequest(@jakarta.validation.constraints.NotNull Boolean enabled) {}
}
