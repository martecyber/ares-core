package com.martecyber.ares.kb.wordlists;

import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.PagedResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Tag(name = "Knowledge base")
@RestController
@RequestMapping("/api/v1/kb/wordlists")
public class KbWordlistController {

    private final KbWordlistService service;

    public KbWordlistController(KbWordlistService service) {
        this.service = service;
    }

    // ── Folders ────────────────────────────────────────────────────────────

    @Operation(summary = "List folders (kb wordlist)", operationId = "listFoldersKbWordlist")
    @GetMapping("/folders")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public List<KbWordlistFolderDto> listFolders() {
        return service.listFolders();
    }

    @Operation(summary = "Create folder (kb wordlist)", operationId = "createFolderKbWordlist")
    @PostMapping("/folders")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public KbWordlistFolderDto createFolder(@Valid @RequestBody NewFolderRequest body) {
        return service.createFolder(body.name(), body.parentId());
    }

    @Operation(summary = "Delete folder (kb wordlist)", operationId = "deleteFolderKbWordlist")
    @DeleteMapping("/folders/{folderId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> deleteFolder(@PathVariable("folderId") Long id) {
        service.deleteFolder(id);
        return ResponseEntity.noContent().build();
    }

    // ── Wordlists ──────────────────────────────────────────────────────────

    @Operation(summary = "List wordlists", operationId = "listWordlists")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','AGENT')")
    public PagedResponse<KbWordlistDto> listWordlists(
        @RequestParam(required = false) Long folderId,
        @RequestParam(required = false, defaultValue = "false") boolean root,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String sortBy,
        @RequestParam(required = false) String sortDir
    ) {
        return service.listWordlists(folderId, root, page, Math.min(size, 200), q, sortBy, sortDir);
    }

    @Operation(summary = "Upload (kb wordlist)", operationId = "uploadKbWordlist")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    @org.springframework.web.bind.annotation.ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public KbWordlistDto upload(
        @RequestParam("file") MultipartFile file,
        @RequestParam(required = false) Long folderId,
        @RequestParam(required = false) String description
    ) throws IOException {
        return service.upload(file, folderId, description);
    }

    @Operation(summary = "Upload zip (kb wordlist)", operationId = "uploadZipKbWordlist")
    @PostMapping(path = "/upload-zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public List<KbWordlistDto> uploadZip(
        @RequestParam("file") MultipartFile file,
        @RequestParam(required = false) Long folderId,
        @RequestParam(required = false, defaultValue = "false") boolean importAllTypes
    ) throws IOException {
        return service.uploadZip(file, folderId, importAllTypes);
    }

    @Operation(summary = "Delete kb wordlist", operationId = "deleteKbWordlist")
    @DeleteMapping("/{wordlistId}")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable("wordlistId") Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bulk delete (kb wordlist)", operationId = "bulkDeleteKbWordlist")
    @PostMapping("/bulk-delete")
    @PreAuthorize("hasRole('MSSP_ADMIN')")
    public ResponseEntity<Void> bulkDelete(@Valid @RequestBody List<Long> ids) {
        if (ids != null && !ids.isEmpty()) service.bulkDelete(ids);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get content (kb wordlist)", operationId = "getContentKbWordlist")
    @GetMapping("/{wordlistId}/content")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','AGENT')")
    public ResponseEntity<byte[]> getContent(@PathVariable("wordlistId") Long id) {
        KbWordlistDto meta = service.getMetadata(id);
        byte[] bytes = service.getContent(id);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + meta.name() + "\"")
            .contentType(MediaType.TEXT_PLAIN)
            .body(bytes);
    }

    @Operation(summary = "Get metadata (kb wordlist)", operationId = "getMetadataKbWordlist")
    @GetMapping("/{wordlistId}/metadata")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR','AGENT')")
    public KbWordlistDto getMetadata(@PathVariable("wordlistId") Long id) {
        return service.getMetadata(id);
    }
}
