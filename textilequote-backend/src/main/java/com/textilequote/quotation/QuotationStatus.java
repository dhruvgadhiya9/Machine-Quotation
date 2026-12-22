package com.textilequote.quotation;

import java.util.EnumSet;
import java.util.Set;

public enum QuotationStatus {
    DRAFT, PENDING_APPROVAL, APPROVED, ISSUED, SENT, VIEWED, ACCEPTED, REJECTED, EXPIRED, CANCELLED;

    /** Statuses whose current version is frozen (issued). */
    public static final Set<QuotationStatus> ISSUED_STATES = EnumSet.of(ISSUED, SENT, VIEWED, ACCEPTED, REJECTED, EXPIRED);
    public static final Set<QuotationStatus> REVISABLE = EnumSet.of(ISSUED, SENT, VIEWED, REJECTED, EXPIRED);
    public static final Set<QuotationStatus> TERMINAL = EnumSet.of(ACCEPTED, CANCELLED);
    /** Statuses counted as still open with the customer. */
    public static final Set<QuotationStatus> OPEN_WITH_CUSTOMER = EnumSet.of(ISSUED, SENT, VIEWED);
}
