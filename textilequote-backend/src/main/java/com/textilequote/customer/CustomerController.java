package com.textilequote.customer;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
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
@RequestMapping("/api/v1/customers")
@Tag(name = "Customers")
public class CustomerController {

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VIEW_CUSTOMERS')")
    public ApiResponse<PageResponse<CustomerDtos.CustomerSummary>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) RecordStatus status,
            @RequestParam(required = false) Customer.Type type, @RequestParam(required = false) String stateCode,
            @RequestParam(required = false) String city,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(service.search(q, status, type, stateCode, city, page, size, sort));
    }

    @GetMapping("/check-duplicate")
    @PreAuthorize("hasAuthority('VIEW_CUSTOMERS')")
    public ApiResponse<List<CustomerDtos.DuplicateMatch>> checkDuplicate(
            @RequestParam(required = false) String gstin, @RequestParam(required = false) String mobile,
            @RequestParam(required = false) String name, @RequestParam(required = false) Long excludeId) {
        return ApiResponse.ok(service.possibleDuplicates(excludeId, gstin, mobile, name));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('VIEW_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(service.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> create(@Valid @RequestBody CustomerDtos.CustomerRequest request) {
        return ApiResponse.ok(service.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> update(@PathVariable Long id,
                                                             @Valid @RequestBody CustomerDtos.CustomerRequest request) {
        return ApiResponse.ok(service.update(id, request));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('DEACTIVATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> activate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.ACTIVE));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('DEACTIVATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(service.setStatus(id, RecordStatus.INACTIVE));
    }

    @PostMapping("/{id}/contacts")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> addContact(@PathVariable Long id,
                                                                 @Valid @RequestBody CustomerDtos.ContactRequest request) {
        return ApiResponse.ok(service.addContact(id, request));
    }

    @PutMapping("/{id}/contacts/{contactId}")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> updateContact(@PathVariable Long id, @PathVariable Long contactId,
                                                                    @Valid @RequestBody CustomerDtos.ContactRequest request) {
        return ApiResponse.ok(service.updateContact(id, contactId, request));
    }

    @DeleteMapping("/{id}/contacts/{contactId}")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> removeContact(@PathVariable Long id, @PathVariable Long contactId) {
        return ApiResponse.ok(service.removeContact(id, contactId));
    }

    @PostMapping("/{id}/addresses")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> addAddress(@PathVariable Long id,
                                                                 @Valid @RequestBody CustomerDtos.AddressRequest request) {
        return ApiResponse.ok(service.addAddress(id, request));
    }

    @PutMapping("/{id}/addresses/{addressId}")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> updateAddress(@PathVariable Long id, @PathVariable Long addressId,
                                                                    @Valid @RequestBody CustomerDtos.AddressRequest request) {
        return ApiResponse.ok(service.updateAddress(id, addressId, request));
    }

    @DeleteMapping("/{id}/addresses/{addressId}")
    @PreAuthorize("hasAuthority('UPDATE_CUSTOMERS')")
    public ApiResponse<CustomerDtos.CustomerResponse> removeAddress(@PathVariable Long id, @PathVariable Long addressId) {
        return ApiResponse.ok(service.removeAddress(id, addressId));
    }
}
