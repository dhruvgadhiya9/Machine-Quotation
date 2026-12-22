package com.textilequote.company;

import com.textilequote.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;

@RestController
@RequestMapping("/api/v1/company")
@Tag(name = "Company")
public class CompanyController {

    private final CompanyService companyService;

    public CompanyController(CompanyService companyService) {
        this.companyService = companyService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VIEW_COMPANY')")
    public ApiResponse<CompanyDtos.CompanyResponse> get() {
        return ApiResponse.ok(companyService.profile());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('UPDATE_COMPANY')")
    public ApiResponse<CompanyDtos.CompanyResponse> update(@Valid @RequestBody CompanyDtos.UpdateCompanyRequest request) {
        return ApiResponse.ok(companyService.update(request));
    }

    @PostMapping(path = "/branding/{asset}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('UPDATE_COMPANY')")
    public ApiResponse<CompanyDtos.CompanyResponse> uploadBranding(@PathVariable String asset,
                                                                   @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(companyService.uploadBranding(asset(asset), file));
    }

    @DeleteMapping("/branding/{asset}")
    @PreAuthorize("hasAuthority('UPDATE_COMPANY')")
    public ApiResponse<CompanyDtos.CompanyResponse> removeBranding(@PathVariable String asset) {
        return ApiResponse.ok(companyService.removeBranding(asset(asset)));
    }

    @GetMapping("/settings")
    @PreAuthorize("hasAnyAuthority('VIEW_COMPANY', 'CREATE_QUOTATIONS')")
    public ApiResponse<CompanyDtos.SettingsResponse> settings() {
        return ApiResponse.ok(CompanyDtos.SettingsResponse.of(companyService.settings()));
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAuthority('MANAGE_SETTINGS')")
    public ApiResponse<CompanyDtos.SettingsResponse> updateSettings(
            @Valid @RequestBody CompanyDtos.UpdateSettingsRequest request) {
        return ApiResponse.ok(companyService.updateSettings(request));
    }

    private static CompanyService.BrandingAsset asset(String value) {
        try {
            return CompanyService.BrandingAsset.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new com.textilequote.common.exception.NotFoundException("Branding asset", value);
        }
    }
}
