package com.martecyber.ares.profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.holidays.HolidayDtos.CalendarDayDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "My account")
@RestController
@RequestMapping("/api/v1/users")
public class ProfileController {

    private final ProfileService service;

    public ProfileController(ProfileService service) { this.service = service; }

    @Operation(summary = "Me (profile)", operationId = "meProfile")
    @GetMapping("/me")
    public ProfileDto me(Authentication auth) {
        return service.get(userId(auth));
    }

    @Operation(summary = "Update profile", operationId = "updateProfile")
    @PatchMapping("/me")
    public ProfileDto update(Authentication auth, @Valid @RequestBody UpdateProfileRequest req) {
        return service.update(userId(auth), req);
    }

    @Operation(summary = "Change password", operationId = "changePassword")
    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(Authentication auth, @Valid @RequestBody ChangePasswordRequest req) {
        service.changePassword(userId(auth), req);
    }

    @Operation(summary = "Upload avatar", operationId = "uploadAvatar")
    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void uploadAvatar(Authentication auth, @RequestParam("file") MultipartFile file) throws IOException {
        service.uploadAvatar(userId(auth), file);
    }

    @Operation(summary = "Delete avatar (profile)", operationId = "deleteAvatarProfile")
    @DeleteMapping("/me/avatar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAvatar(Authentication auth) {
        service.deleteAvatar(userId(auth));
    }

    // ── Out of Office ─────────────────────────────────────────────

    @Operation(summary = "List my ooo (profile)", operationId = "listMyOooProfile")
    @GetMapping("/me/ooo")
    public List<UserOutOfOfficeDto> listMyOoo(Authentication auth,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {
        Long uid = userId(auth);
        if (start != null && end != null)
            return service.listOooByRange(uid, LocalDate.parse(start), LocalDate.parse(end));
        return service.listOoo(uid);
    }

    @Operation(summary = "Create ooo (profile)", operationId = "createOooProfile")
    @PostMapping("/me/ooo")
    @ResponseStatus(HttpStatus.CREATED)
    public UserOutOfOfficeDto createOoo(Authentication auth, @Valid @RequestBody CreateOooRequest req) {
        return service.createOoo(userId(auth), req);
    }

    @Operation(summary = "Delete ooo (profile)", operationId = "deleteOooProfile")
    @DeleteMapping("/me/ooo/{oooId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOoo(Authentication auth, @PathVariable("oooId") Long id) {
        service.deleteOoo(userId(auth), id);
    }

    @Operation(summary = "User ooo (profile)", operationId = "userOooProfile")
    @GetMapping("/{userId}/ooo")
    public List<UserOutOfOfficeDto> userOoo(@PathVariable Long userId,
            @RequestParam(required = false) String start,
            @RequestParam(required = false) String end) {
        if (start != null && end != null)
            return service.listOooByRange(userId, LocalDate.parse(start), LocalDate.parse(end));
        return service.listOoo(userId);
    }

    // ── Holiday calendar (read-only for the user; assignment is admin-only) ──

    /** Resolved holiday days for the current user inside [start, end]. */
    @Operation(summary = "My holidays (profile)", operationId = "myHolidaysProfile")
    @GetMapping("/me/holidays")
    public List<CalendarDayDto> myHolidays(Authentication auth,
            @RequestParam String start, @RequestParam String end) {
        return service.listMyHolidays(userId(auth), LocalDate.parse(start), LocalDate.parse(end));
    }

    // Public endpoint — no auth required, serves avatar image bytes
    @Operation(summary = "Avatar (profile)", operationId = "avatarProfile")
    @GetMapping("/{userId}/avatar")
    public ResponseEntity<byte[]> avatar(@PathVariable Long userId) {
        ProfileService.AvatarData av = service.getAvatar(userId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(av.mime()))
            .header("Cache-Control", "public, max-age=86400")
            .body(av.data());
    }

    private static Long userId(Authentication auth) {
        return Long.parseLong(auth.getName());
    }
}
