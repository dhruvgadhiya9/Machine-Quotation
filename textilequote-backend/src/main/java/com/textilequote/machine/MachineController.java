package com.textilequote.machine;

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
@RequestMapping("/api/v1/machines")
@Tag(name = "Machines")
public class MachineController {

    private final MachineService service;

    public MachineController(MachineService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<PageResponse<MachineDtos.MachineSummary>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) RecordStatus status,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) String brand,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(service.search(q, status, categoryId, brand, page, size, sort));
    }

    @GetMapping("/brands")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<List<String>> brands() {
        return ApiResponse.ok(service.brands());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('VIEW_MACHINES', 'CREATE_QUOTATIONS')")
    public ApiResponse<MachineDtos.MachineResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> create(@Valid @RequestBody MachineDtos.MachineRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> update(@PathVariable Long id,
                                                           @Valid @RequestBody MachineDtos.MachineRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @PostMapping("/{id}/duplicate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> duplicate(@PathVariable Long id) {
        return ApiResponse.ok(service.duplicate(id));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> activate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.ACTIVE));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.INACTIVE));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('DELETE_UNUSED_MACHINES')")
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> addImages(@PathVariable Long id,
                                                              @RequestParam("file") List<MultipartFile> files) {
        return ApiResponse.ok(service.addImages(id, files));
    }

    @PutMapping("/{id}/images/order")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> reorderImages(@PathVariable Long id,
                                                                  @Valid @RequestBody MachineDtos.ImageOrderRequest request) {
        return ApiResponse.ok(service.reorderImages(id, request.imageIds()));
    }

    @PostMapping("/{id}/images/{imageId}/primary")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> primary(@PathVariable Long id, @PathVariable Long imageId) {
        return ApiResponse.ok(service.setPrimaryImage(id, imageId));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> removeImage(@PathVariable Long id, @PathVariable Long imageId) {
        return ApiResponse.ok(service.removeImage(id, imageId));
    }

    @PostMapping(path = "/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> addDocument(@PathVariable Long id,
                                                                @RequestParam("file") MultipartFile file,
                                                                @RequestParam(required = false) MachineDocument.Type documentType,
                                                                @RequestParam(required = false) String title) {
        return ApiResponse.ok(service.addDocument(id, file, documentType, title));
    }

    @DeleteMapping("/{id}/documents/{documentId}")
    @PreAuthorize("hasAuthority('UPDATE_MACHINES')")
    public ApiResponse<MachineDtos.MachineResponse> removeDocument(@PathVariable Long id, @PathVariable Long documentId) {
        return ApiResponse.ok(service.removeDocument(id, documentId));
    }
}
