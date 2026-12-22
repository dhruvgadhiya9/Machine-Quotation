package com.textilequote.quotation;

import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import org.springframework.stereotype.Component;

/** Record-level authorization for quotations (endpoint-level permissions are checked separately). */
@Component
public class QuotationAccess {

    public boolean own(Quotation q, CurrentUser u) {
        return q.getCreatedBy().equals(u.userId());
    }

    public boolean canView(Quotation q, CurrentUser u) {
        return u.has(PermissionCodes.VIEW_ALL_QUOTATIONS)
                || (u.has(PermissionCodes.VIEW_OWN_QUOTATIONS) && own(q, u))
                || (u.has(PermissionCodes.APPROVE_QUOTATIONS) && q.getStatus() == QuotationStatus.PENDING_APPROVAL);
    }

    public boolean canEdit(Quotation q, CurrentUser u) {
        return q.getStatus() == QuotationStatus.DRAFT
                && (u.has(PermissionCodes.UPDATE_ALL_DRAFTS) || (u.has(PermissionCodes.UPDATE_OWN_DRAFTS) && own(q, u)));
    }

    public boolean canSubmit(Quotation q, CurrentUser u) {
        return canEdit(q, u);
    }

    public boolean canIssue(Quotation q, CurrentUser u, boolean approvalRequired) {
        if (q.getStatus() == QuotationStatus.DRAFT) {
            return canEdit(q, u) && u.has(PermissionCodes.ISSUE_QUOTATIONS)
                    && (!approvalRequired || u.has(PermissionCodes.APPROVE_QUOTATIONS));
        }
        if (q.getStatus() == QuotationStatus.APPROVED) {
            return u.has(PermissionCodes.ISSUE_QUOTATIONS) || own(q, u);
        }
        return false;
    }

    public boolean canApprove(Quotation q, CurrentUser u) {
        return q.getStatus() == QuotationStatus.PENDING_APPROVAL && u.has(PermissionCodes.APPROVE_QUOTATIONS)
                && !own(q, u);
    }

    public boolean canRevise(Quotation q, CurrentUser u) {
        return QuotationStatus.REVISABLE.contains(q.getStatus()) && u.has(PermissionCodes.REVISE_QUOTATIONS)
                && (own(q, u) || u.has(PermissionCodes.VIEW_ALL_QUOTATIONS));
    }

    public boolean canCancel(Quotation q, CurrentUser u) {
        return !QuotationStatus.TERMINAL.contains(q.getStatus())
                && ((own(q, u) && u.has(PermissionCodes.CREATE_QUOTATIONS))
                || u.has(PermissionCodes.UPDATE_ALL_DRAFTS) || u.has(PermissionCodes.ISSUE_QUOTATIONS));
    }

    public boolean canMarkSent(Quotation q, CurrentUser u) {
        return q.getStatus() == QuotationStatus.ISSUED && (own(q, u) || u.has(PermissionCodes.ISSUE_QUOTATIONS));
    }

    public boolean canRecordOutcome(Quotation q, CurrentUser u) {
        return QuotationStatus.OPEN_WITH_CUSTOMER.contains(q.getStatus())
                && (own(q, u) || u.has(PermissionCodes.ISSUE_QUOTATIONS));
    }

    public boolean canDownload(Quotation q, CurrentUser u) {
        return u.has(PermissionCodes.DOWNLOAD_QUOTATIONS) && canView(q, u);
    }

    public QuotationDtos.Actions actions(Quotation q, CurrentUser u, boolean approvalRequired) {
        return new QuotationDtos.Actions(canEdit(q, u), canSubmit(q, u), canIssue(q, u, approvalRequired),
                canApprove(q, u), canRevise(q, u), canCancel(q, u), canMarkSent(q, u), canRecordOutcome(q, u),
                canDownload(q, u));
    }
}
