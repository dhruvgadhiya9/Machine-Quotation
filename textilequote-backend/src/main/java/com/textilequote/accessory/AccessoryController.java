package com.textilequote.accessory;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accessories")
@Tag(name = "Accessories")
public class AccessoryController {

    private final AccessoryService service;

    public AccessoryController(AccessoryService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<PageResponse<AccessoryService.AccessoryResponse>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) RecordStatus status,
            @RequestParam(required = false) Long machineId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return ApiResponse.ok(service.search(q, status, machineId, page, size, sort));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<AccessoryService.AccessoryResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @GetMapping("/{id}/machines")
    @PreAuthorize("hasAuthority('VIEW_MACHINES')")
    public ApiResponse<List<Long>> machines(@PathVariable Long id) {
        return ApiResponse.ok(service.machineIds(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> create(@Valid @RequestBody AccessoryService.AccessoryRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> update(@PathVariable Long id,
                                                                  @Valid @RequestBody AccessoryService.AccessoryRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> activate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.ACTIVE));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.INACTIVE));
    }

    @PostMapping(path = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> uploadImage(@PathVariable Long id,
                                                                       @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(service.uploadImage(id, file));
    }

    @DeleteMapping("/{id}/image")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<AccessoryService.AccessoryResponse> removeImage(@PathVariable Long id) {
        return ApiResponse.ok(service.removeImage(id));
    }
}
