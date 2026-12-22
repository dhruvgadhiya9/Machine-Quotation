package com.textilequote.tax;

import com.textilequote.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tax-rates")
@Tag(name = "Tax rates")
public class TaxRateController {

    private final TaxRateService service;

    public TaxRateController(TaxRateService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS', 'VIEW_COMPANY')")
    public ApiResponse<List<TaxRateService.TaxRateResponse>> list() {
        return ApiResponse.ok(service.list());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
    public ApiResponse<TaxRateService.TaxRateResponse> create(@Valid @RequestBody TaxRateService.TaxRateRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
    public ApiResponse<TaxRateService.TaxRateResponse> update(@PathVariable Long id,
                                                              @Valid @RequestBody TaxRateService.TaxRateRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }
}
