package com.textilequote.quotation;

/** Called inside the issue transaction after a version has been frozen (e.g. to render its PDF). */
public interface IssuedQuotationListener {

    void onIssued(Quotation quotation, QuotationVersion version);
}
