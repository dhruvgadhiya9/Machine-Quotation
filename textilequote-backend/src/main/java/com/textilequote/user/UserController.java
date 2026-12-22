package com.textilequote.user;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Employees")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('VIEW_USERS')")
    public ApiResponse<PageResponse<UserDtos.UserResponse>> list(
            @RequestParam(required = false) String q, @RequestParam(required = false) RecordStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return ApiResponse.ok(userService.search(q, status, page, size, sort));
    }

    @GetMapping("/approvers")
    @PreAuthorize("hasAnyAuthority('CREATE_QUOTATIONS', 'APPROVE_QUOTATIONS')")
    public ApiResponse<List<UserDtos.UserSummary>> approvers() {
        return ApiResponse.ok(userService.approvers());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('VIEW_USERS')")
    public ApiResponse<UserDtos.UserResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(userService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CREATE_USERS')")
    public ApiResponse<UserDtos.UserResponse> create(@Valid @RequestBody UserDtos.CreateUserRequest request) {
        return ApiResponse.ok(userService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('UPDATE_USERS')")
    public ApiResponse<UserDtos.UserResponse> update(@PathVariable Long id,
                                                     @Valid @RequestBody UserDtos.UpdateUserRequest request) {
        return ApiResponse.ok(userService.update(id, request));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('DEACTIVATE_USERS')")
    public ApiResponse<UserDtos.UserResponse> activate(@PathVariable Long id) {
        return ApiResponse.ok(userService.setStatus(id, RecordStatus.ACTIVE));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('DEACTIVATE_USERS')")
    public ApiResponse<UserDtos.UserResponse> deactivate(@PathVariable Long id) {
        return ApiResponse.ok(userService.setStatus(id, RecordStatus.INACTIVE));
    }

    @PostMapping("/{id}/reset-password")
    @PreAuthorize("hasAuthority('UPDATE_USERS')")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @Valid @RequestBody UserDtos.ResetUserPasswordRequest request) {
        userService.resetPassword(id, request.password());
        return ApiResponse.ok(null, "Password updated and all sessions of the employee were signed out");
    }
}
