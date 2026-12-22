package com.textilequote.quotation;

import com.textilequote.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@Tag(name = "Quotation documents")
public class QuotationDocumentController {

    private static final String VIEW = "hasAnyAuthority('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS', 'APPROVE_QUOTATIONS')";

    private final QuotationDocumentService service;

    public QuotationDocumentController(QuotationDocumentService service) {
        this.service = service;
    }

    @GetMapping("/api/v1/quotations/{id}/pdf")
    @PreAuthorize("hasAuthority('DOWNLOAD_QUOTATIONS')")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id, @RequestParam(required = false) Integer version,
                                      @RequestParam(defaultValue = "false") boolean inline) {
        return pdfResponse(service.issuedPdf(id, version), inline);
    }

    @GetMapping("/api/v1/quotations/{id}/preview")
    @PreAuthorize(VIEW)
    public ResponseEntity<byte[]> preview(@PathVariable Long id) {
        return pdfResponse(service.preview(id), true);
    }

    @GetMapping("/api/v1/quotations/{id}/documents")
    @PreAuthorize(VIEW)
    public ApiResponse<List<QuotationDocumentService.DocumentResponse>> documents(@PathVariable Long id) {
        return ApiResponse.ok(service.documents(id));
    }

    @PostMapping("/api/v1/quotations/{id}/share")
    @PreAuthorize("hasAuthority('DOWNLOAD_QUOTATIONS')")
    public ApiResponse<QuotationDocumentService.ShareResponse> share(@PathVariable Long id,
                                                                     @RequestBody(required = false) QuotationDocumentService.ShareRequest request) {
        return ApiResponse.ok(service.share(id, request));
    }

    @DeleteMapping("/api/v1/quotations/{id}/share")
    @PreAuthorize("hasAuthority('DOWNLOAD_QUOTATIONS')")
    public ApiResponse<Void> revoke(@PathVariable Long id) {
        service.revokeShares(id);
        return ApiResponse.ok(null, "Share links revoked");
    }

    /** Unauthenticated: the random token in the link is the credential. */
    @GetMapping("/api/v1/public/quotation-documents/{token}")
    public ResponseEntity<byte[]> shared(@PathVariable String token) {
        return pdfResponse(service.shared(token), true);
    }

    static ResponseEntity<byte[]> pdfResponse(QuotationDocumentService.Pdf pdf, boolean inline) {
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(pdf.fileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(pdf.content());
    }
}
