package com.martecyber.ares.files;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.martecyber.ares.common.web.QueryRef;
import com.martecyber.ares.common.PagedResponse;
import com.martecyber.ares.files.dto.FileMetadataDto;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@Tag(name = "Files")
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileService svc;

    public FileController(FileService svc) { this.svc = svc; }

    @Operation(summary = "List files", operationId = "listFiles")
    @GetMapping
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public PagedResponse<FileMetadataDto> list(
        @QueryRef(QueryRef.Kind.ORGANIZATION) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @QueryRef(QueryRef.Kind.FINDING) Long findingId,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "50") int size
    ) {
        return PagedResponse.of(svc.list(organizationId, projectId, findingId, page, size));
    }

    @Operation(summary = "Get file", operationId = "getFile")
    @GetMapping("/{fileId}")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FileMetadataDto get(@PathVariable("fileId") Long id) { return svc.getMetadata(id); }

    @Operation(summary = "Upload (file)", operationId = "uploadFile")
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public FileMetadataDto upload(
        @RequestPart("file") MultipartFile file,
        @QueryRef(value = QueryRef.Kind.ORGANIZATION, required = true) Long organizationId,
        @QueryRef(QueryRef.Kind.PROJECT) Long projectId,
        @QueryRef(QueryRef.Kind.FINDING) Long findingId
    ) throws IOException {
        return svc.upload(file, organizationId, projectId, findingId);
    }

    @Operation(summary = "Download (file)", operationId = "downloadFile")
    @GetMapping("/{fileId}/download")
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public ResponseEntity<byte[]> download(@PathVariable("fileId") Long id) throws IOException {
        FileMetadataDto meta = svc.getMetadata(id);
        byte[] data = svc.download(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(meta.contentType()));
        headers.setContentDisposition(ContentDisposition.attachment().filename(meta.originalName()).build());
        headers.setContentLength(data.length);
        return ResponseEntity.ok().headers(headers).body(data);
    }

    @Operation(summary = "Delete file", operationId = "deleteFile")
    @DeleteMapping("/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('MSSP_ADMIN','MSSP_OPERATOR')")
    public void delete(@PathVariable("fileId") Long id) throws IOException { svc.delete(id); }
}
