package com.textilequote.report;

import com.textilequote.audit.AuditService;
import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.util.Csv;
import com.textilequote.quotation.QuotationStatus;
import com.textilequote.report.ReportDtos.Filter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Dashboard and reports")
public class ReportController {

    private final ReportService service;
    private final AuditService auditService;

    public ReportController(ReportService service, AuditService auditService) {
        this.service = service;
        this.auditService = auditService;
    }

    private Filter filter(LocalDate from, LocalDate to, Long createdBy, Long customerId, Set<QuotationStatus> status) {
        return service.scope(from, to, createdBy, customerId, status);
    }

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyAuthority('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS')")
    public ApiResponse<ReportDtos.Dashboard> dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long createdBy) {
        return ApiResponse.ok(service.dashboard(filter(from, to, createdBy, null, null)));
    }

    @GetMapping("/reports/quotations")
    @PreAuthorize("hasAuthority('VIEW_REPORTS')")
    public ApiResponse<PageResponse<ReportDtos.RegisterRow>> register(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long createdBy, @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Set<QuotationStatus> status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return ApiResponse.ok(service.register(filter(from, to, createdBy, customerId, status), page, size));
    }

    @GetMapping("/reports/{type:sales|customers|machines|tax}")
    @PreAuthorize("hasAuthority('VIEW_REPORTS')")
    public ApiResponse<List<?>> summary(@PathVariable String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long createdBy, @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Set<QuotationStatus> status) {
        Filter f = filter(from, to, createdBy, customerId, status);
        return ApiResponse.ok(switch (type) {
            case "sales" -> service.salesByUser(f);
            case "customers" -> service.customers(f);
            case "machines" -> service.machines(f);
            default -> service.tax(f);
        });
    }

    @GetMapping("/reports/{type}/export")
    @PreAuthorize("hasAuthority('VIEW_REPORTS') and hasAuthority('EXPORT_REPORTS')")
    public ResponseEntity<byte[]> export(@PathVariable String type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long createdBy, @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) Set<QuotationStatus> status) {
        Filter f = filter(from, to, createdBy, customerId, status);
        Csv csv = new Csv();
        switch (type) {
            case "quotations" -> {
                csv.row("Quotation no.", "Version", "Date", "Valid until", "Customer", "Sales person", "Status",
                        "Currency", "Taxable value", "Total tax", "Grand total");
                service.registerAll(f).forEach(r -> csv.row(r.quotationNumber(), r.versionNo(), r.quotationDate(),
                        r.validUntil(), r.customerName(), r.createdByName(), r.status(), r.currency(), r.taxableAmount(),
                        r.totalTax(), r.grandTotal()));
            }
            case "sales" -> {
                csv.row("Sales person", "Currency", "Quotations", "Issued", "Accepted", "Rejected", "Quoted value",
                        "Accepted value", "Win rate %");
                service.salesByUser(f).forEach(r -> csv.row(r.userName(), r.currency(), r.quotations(), r.quoted(),
                        r.accepted(), r.rejected(), r.quotedValue(), r.acceptedValue(), r.winRatePercent()));
            }
            case "customers" -> {
                csv.row("Customer", "Currency", "Quotations", "Issued", "Accepted", "Quoted value", "Accepted value",
                        "Last quotation");
                service.customers(f).forEach(r -> csv.row(r.customerName(), r.currency(), r.quotations(), r.quoted(),
                        r.accepted(), r.quotedValue(), r.acceptedValue(), r.lastQuotationDate()));
            }
            case "machines" -> {
                csv.row("Machine", "Category", "Currency", "Quotations", "Quantity quoted", "Quantity accepted",
                        "Taxable value");
                service.machines(f).forEach(r -> csv.row(r.name(), r.categoryName(), r.currency(), r.quotations(),
                        r.quantity(), r.acceptedQuantity(), r.taxableValue()));
            }
            case "tax" -> {
                csv.row("HSN/SAC", "GST rate %", "Currency", "Quotations", "Taxable value", "CGST", "SGST", "IGST",
                        "Total tax");
                service.tax(f).forEach(r -> csv.row(r.hsnCode(), r.gstRate(), r.currency(), r.quotations(),
                        r.taxableAmount(), r.cgst(), r.sgst(), r.igst(), r.totalTax()));
            }
            default -> throw new NotFoundException("Report", type);
        }
        auditService.record("REPORT", null, "EXPORTED", Map.of("report", type, "from", f.from().toString(),
                "to", f.to().toString()));
        String name = "textilequote-" + type + "-" + f.from() + "-to-" + f.to() + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(csv.bytes());
    }
}
