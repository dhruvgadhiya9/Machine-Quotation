package com.textilequote.quotation;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Quotations")
public class QuotationController {

    private static final String VIEW = "hasAnyAuthority('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS')";

    private final QuotationService service;
    private final QuotationTemplateService templateService;

    public QuotationController(QuotationService service, QuotationTemplateService templateService) {
        this.service = service;
        this.templateService = templateService;
    }

    @GetMapping("/quotations")
    @PreAuthorize(VIEW)
    public ApiResponse<PageResponse<QuotationDtos.QuotationSummary>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) List<QuotationStatus> status,
            @RequestParam(required = false) Long customerId, @RequestParam(required = false) Long createdBy,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(service.search(q, status, customerId, createdBy, from, to, page, size, sort));
    }

    @GetMapping("/customers/{customerId}/quotations")
    @PreAuthorize(VIEW)
    public ApiResponse<PageResponse<QuotationDtos.QuotationSummary>> customerQuotations(
            @PathVariable Long customerId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(service.search(null, null, customerId, null, null, null, page, size, "updatedAt,desc"));
    }

    @GetMapping("/quotations/defaults")
    @PreAuthorize("hasAuthority('CREATE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.Defaults> defaults(@RequestParam(required = false) Long customerId) {
        return ApiResponse.ok(service.defaults(customerId));
    }

    @PostMapping("/quotations/calculate")
    @PreAuthorize("hasAnyAuthority('CREATE_QUOTATIONS', 'UPDATE_OWN_DRAFTS', 'UPDATE_ALL_DRAFTS')")
    public ApiResponse<QuotationDtos.VersionResponse> calculate(@Valid @RequestBody QuotationDtos.QuotationRequest request,
                                                                @RequestParam(required = false) Long quotationId) {
        return ApiResponse.ok(service.calculate(request, quotationId));
    }

    @PostMapping("/quotations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.QuotationResponse> create(@Valid @RequestBody QuotationDtos.QuotationRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @GetMapping("/quotations/{id}")
    @PreAuthorize(VIEW + " or hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.QuotationResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PutMapping("/quotations/{id}")
    @PreAuthorize("hasAnyAuthority('UPDATE_OWN_DRAFTS', 'UPDATE_ALL_DRAFTS')")
    public ApiResponse<QuotationDtos.QuotationResponse> update(@PathVariable Long id,
                                                               @Valid @RequestBody QuotationDtos.QuotationRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @GetMapping("/quotations/{id}/versions/{versionNo}")
    @PreAuthorize(VIEW + " or hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.VersionResponse> version(@PathVariable Long id, @PathVariable int versionNo) {
        return ApiResponse.ok(service.getVersion(id, versionNo));
    }

    @GetMapping("/quotations/{id}/history")
    @PreAuthorize(VIEW + " or hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<List<QuotationDtos.HistoryEntry>> history(@PathVariable Long id) {
        return ApiResponse.ok(service.history(id));
    }

    @GetMapping("/quotation-templates")
    @PreAuthorize("hasAnyAuthority('VIEW_COMPANY', 'CREATE_QUOTATIONS')")
    public ApiResponse<List<QuotationDtos.TemplateResponse>> templates() {
        return ApiResponse.ok(templateService.list());
    }

    @PutMapping("/quotation-templates/{id}")
    @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
    public ApiResponse<QuotationDtos.TemplateResponse> updateTemplate(@PathVariable Long id,
                                                                      @Valid @RequestBody QuotationDtos.TemplateRequest request) {
        return ApiResponse.ok(templateService.update(id, request));
    }
}
