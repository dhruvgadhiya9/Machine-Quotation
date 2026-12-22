package com.textilequote.file;

import com.textilequote.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Read access to stored files. Uploads happen through the owning module's endpoint (machine images,
 * company logo, ...) so each upload is authorised by that module's permissions.
 */
@RestController
@RequestMapping("/api/v1/files")
@Tag(name = "Files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @GetMapping("/{id}")
    public ApiResponse<FileResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(FileResponse.of(fileService.access(id)));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        StoredFile file = fileService.get(id);
        return stream(file, fileService.readContent(file), true);
    }

    /** Signed, expiring URL (local storage backend). No authentication header needed: the signature is the credential. */
    @GetMapping("/public/{id}")
    public ResponseEntity<byte[]> signed(@PathVariable Long id, @RequestParam("exp") long expires,
                                         @RequestParam("sig") String signature) {
        StoredFile file = fileService.verifySignedAccess(id, expires, signature);
        return stream(file, fileService.readContent(file), false);
    }

    static ResponseEntity<byte[]> stream(StoredFile file, byte[] content, boolean attachment) {
        ContentDisposition disposition = (attachment ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.getOriginalName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header(HttpHeaders.CACHE_CONTROL, "private, max-age=300")
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }
}
