package com.textilequote.machinecategory;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.specification.SpecificationDtos;
import com.textilequote.specification.SpecificationFieldService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Machine categories & specification fields")
public class MachineCategoryController {

    private final MachineCategoryService categoryService;
    private final SpecificationFieldService fieldService;

    public MachineCategoryController(MachineCategoryService categoryService, SpecificationFieldService fieldService) {
        this.categoryService = categoryService;
        this.fieldService = fieldService;
    }

    @GetMapping("/machine-categories")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<List<MachineCategoryService.CategoryResponse>> list(@RequestParam(required = false) RecordStatus status) {
        return ApiResponse.ok(categoryService.list(status));
    }

    @GetMapping("/machine-categories/{id}")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<MachineCategoryService.CategoryResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(MachineCategoryService.CategoryResponse.of(categoryService.find(id)));
    }

    @PostMapping("/machine-categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_MACHINES')")
    public ApiResponse<MachineCategoryService.CategoryResponse> create(
            @Valid @RequestBody MachineCategoryService.CategoryRequest request) {
        return ApiResponse.ok(categoryService.create(request));
    }

    @PutMapping("/machine-categories/{id}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineCategoryService.CategoryResponse> update(
            @PathVariable Long id, @Valid @RequestBody MachineCategoryService.CategoryRequest request) {
        return ApiResponse.ok(categoryService.update(id, request));
    }

    @PostMapping("/machine-categories/{id}/activate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineCategoryService.CategoryResponse> activate(@PathVariable Long id) {
        return ApiResponse.ok(categoryService.setStatus(id, RecordStatus.ACTIVE));
    }

    @PostMapping("/machine-categories/{id}/deactivate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineCategoryService.CategoryResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(categoryService.setStatus(id, RecordStatus.INACTIVE));
    }

    @GetMapping("/machine-categories/{id}/fields")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<List<SpecificationDtos.FieldResponse>> fields(@PathVariable Long id) {
        return ApiResponse.ok(fieldService.list(id));
    }

    @PostMapping("/machine-categories/{id}/fields")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<SpecificationDtos.FieldResponse> createField(@PathVariable Long id,
                                                                    @Valid @RequestBody SpecificationDtos.FieldRequest request) {
        return ApiResponse.ok(fieldService.create(id, request));
    }

    @PutMapping("/machine-categories/{id}/fields/order")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<List<SpecificationDtos.FieldResponse>> reorder(@PathVariable Long id,
                                                                      @Valid @RequestBody SpecificationDtos.OrderRequest request) {
        return ApiResponse.ok(fieldService.reorder(id, request.fieldIds()));
    }

    @PutMapping("/specification-fields/{fieldId}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<SpecificationDtos.FieldResponse> updateField(@PathVariable Long fieldId,
                                                                    @Valid @RequestBody SpecificationDtos.FieldRequest request) {
        return ApiResponse.ok(fieldService.update(fieldId, request));
    }

    @DeleteMapping("/specification-fields/{fieldId}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<SpecificationDtos.DeleteResult> deleteField(@PathVariable Long fieldId) {
        return ApiResponse.ok(fieldService.delete(fieldId));
    }
}
