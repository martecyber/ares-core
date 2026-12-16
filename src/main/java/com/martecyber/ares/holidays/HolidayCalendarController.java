package com.martecyber.ares.holidays;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.holidays.HolidayDtos.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Admin CRUD for holiday calendars and their day entries. Users opt into a calendar
 * via the profile endpoints (see ProfileController).
 */
@Tag(name = "Holiday calendars")
@RestController
@RequestMapping("/api/v1/holiday-calendars")
public class HolidayCalendarController {

    private final HolidayCalendarService service;

    public HolidayCalendarController(HolidayCalendarService service) {
        this.service = service;
    }

    @Operation(summary = "List holiday calendars", operationId = "listHolidayCalendars")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<CalendarDto> list() {
        return service.list();
    }

    @Operation(summary = "Get holiday calendar", operationId = "getHolidayCalendar")
    @GetMapping("/{holidayCalendarId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public CalendarDto get(@PathVariable("holidayCalendarId") Long id) {
        return service.get(id);
    }

    @Operation(summary = "Create holiday calendar", operationId = "createHolidayCalendar")
    @PostMapping
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<CalendarDto> create(@Valid @RequestBody CreateCalendarRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(req));
    }

    @Operation(summary = "Update holiday calendar", operationId = "updateHolidayCalendar")
    @PatchMapping("/{holidayCalendarId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public CalendarDto update(@PathVariable("holidayCalendarId") Long id, @Valid @RequestBody UpdateCalendarRequest req) {
        return service.update(id, req);
    }

    @Operation(summary = "Delete holiday calendar", operationId = "deleteHolidayCalendar")
    @DeleteMapping("/{holidayCalendarId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("holidayCalendarId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ── Days ──────────────────────────────────────────────────────

    @Operation(summary = "List days (holiday calendar)", operationId = "listDaysHolidayCalendar")
    @GetMapping("/{holidayCalendarId}/days")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<CalendarDayDto> listDays(@PathVariable("holidayCalendarId") Long id) {
        return service.listDays(id);
    }

    @Operation(summary = "Add day (holiday calendar)", operationId = "addDayHolidayCalendar")
    @PostMapping("/{holidayCalendarId}/days")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<CalendarDayDto> addDay(@PathVariable("holidayCalendarId") Long id,
                                                  @Valid @RequestBody CreateDayRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addDay(id, req));
    }

    @Operation(summary = "Delete day (holiday calendar)", operationId = "deleteDayHolidayCalendar")
    @DeleteMapping("/{holidayCalendarId}/days/{dayId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deleteDay(@PathVariable("holidayCalendarId") Long id, @PathVariable Long dayId) {
        service.deleteDay(id, dayId);
        return ResponseEntity.noContent().build();
    }
}
