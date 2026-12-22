package com.textilequote.quotation;

import com.textilequote.common.api.ApiResponse;
import com.textilequote.common.api.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Quotation workflow")
public class QuotationWorkflowController {

    private static final String VIEW = "hasAnyAuthority('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS', 'APPROVE_QUOTATIONS')";

    private final QuotationWorkflowService service;
    public QuotationWorkflowController(QuotationWorkflowService service) {
        this.service = service;
    }

    @PostMapping("/quotations/{id}/submit")
    @PreAuthorize("hasAnyAuthority('UPDATE_OWN_DRAFTS', 'UPDATE_ALL_DRAFTS')")
    public ApiResponse<QuotationDtos.QuotationResponse> submit(@PathVariable Long id,
                                                               @Valid @RequestBody(required = false) QuotationWorkflowService.SubmitRequest request) {
        return ApiResponse.ok(service.submit(id, request));
    }

    @PostMapping("/quotations/{id}/withdraw")
    @PreAuthorize("hasAnyAuthority('UPDATE_OWN_DRAFTS', 'UPDATE_ALL_DRAFTS')")
    public ApiResponse<QuotationDtos.QuotationResponse> withdraw(@PathVariable Long id,
                                                                 @Valid @RequestBody(required = false) QuotationWorkflowService.CommentRequest request) {
        return ApiResponse.ok(service.withdraw(id, request));
    }

    @PostMapping("/quotations/{id}/issue")
    @PreAuthorize(VIEW)
    public ApiResponse<QuotationDtos.QuotationResponse> issue(@PathVariable Long id) {
        return ApiResponse.ok(service.issue(id));
    }

    @PostMapping("/quotations/{id}/status")
    @PreAuthorize(VIEW)
    public ApiResponse<QuotationDtos.QuotationResponse> status(@PathVariable Long id,
                                                               @Valid @RequestBody QuotationWorkflowService.StatusRequest request) {
        return ApiResponse.ok(service.changeStatus(id, request));
    }

    @PostMapping("/quotations/{id}/cancel")
    @PreAuthorize(VIEW)
    public ApiResponse<QuotationDtos.QuotationResponse> cancel(@PathVariable Long id,
                                                               @Valid @RequestBody QuotationWorkflowService.ReasonRequest request) {
        return ApiResponse.ok(service.cancel(id, request));
    }

    @PostMapping("/quotations/{id}/revise")
    @PreAuthorize("hasAuthority('REVISE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.QuotationResponse> revise(@PathVariable Long id,
                                                               @Valid @RequestBody(required = false) QuotationWorkflowService.CommentRequest request) {
        return ApiResponse.ok(service.revise(id, request));
    }

    @GetMapping("/quotations/{id}/approvals")
    @PreAuthorize(VIEW)
    public ApiResponse<List<QuotationWorkflowService.ApprovalResponse>> approvalsOf(@PathVariable Long id) {
        return ApiResponse.ok(service.approvalsOf(id));
    }

    @GetMapping("/approvals")
    @PreAuthorize("hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<PageResponse<QuotationWorkflowService.ApprovalResponse>> approvals(
            @RequestParam(required = false) QuotationApproval.Status status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(service.approvals(status, page, size));
    }

    @PostMapping("/approvals/{approvalId}/approve")
    @PreAuthorize("hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.QuotationResponse> approve(@PathVariable Long approvalId,
                                                                @Valid @RequestBody(required = false) QuotationWorkflowService.CommentRequest request) {
        return ApiResponse.ok(service.approve(approvalId, request));
    }

    @PostMapping("/approvals/{approvalId}/reject")
    @PreAuthorize("hasAuthority('APPROVE_QUOTATIONS')")
    public ApiResponse<QuotationDtos.QuotationResponse> reject(@PathVariable Long approvalId,
                                                               @Valid @RequestBody QuotationWorkflowService.ReasonRequest request) {
        return ApiResponse.ok(service.reject(approvalId, request));
    }
}
