package com.textilequote.report;

import com.textilequote.quotation.QuotationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class ReportDtos {

    private ReportDtos() {
    }

    /** Filters shared by dashboard and reports. Dates refer to the quotation date. */
    public record Filter(LocalDate from, LocalDate to, Long createdBy, Long customerId, Set<QuotationStatus> statuses) {
    }

    public record Amount(String currency, BigDecimal amount) {
    }

    public record StatusCount(QuotationStatus status, long count) {
    }

    public record Kpis(long created, long quoted, long accepted, long rejected, long expired, BigDecimal winRatePercent,
                       List<Amount> quotedValue, List<Amount> acceptedValue, List<Amount> openPipeline,
                       long pendingApprovals) {
    }

    public record TrendPoint(String month, long created, long accepted, BigDecimal quotedValue, BigDecimal acceptedValue) {
    }

    public record QuotationLine(Long id, String quotationNumber, LocalDate quotationDate, LocalDate validUntil,
                                String customerName, QuotationStatus status, String currency, BigDecimal grandTotal,
                                String createdByName) {
    }

    public record TopCustomer(Long customerId, String customerName, long quotations, BigDecimal quotedValue) {
    }

    public record TopMachine(Long machineId, String name, BigDecimal quantity, long quotations) {
    }

    public record Dashboard(LocalDate from, LocalDate to, String primaryCurrency, boolean companyWide, Kpis kpis,
                            List<StatusCount> byStatus, List<TrendPoint> trend, List<QuotationLine> expiringSoon,
                            List<QuotationLine> recent, List<TopCustomer> topCustomers, List<TopMachine> topMachines) {
    }

    public record RegisterRow(Long id, String quotationNumber, int versionNo, LocalDate quotationDate,
                              LocalDate validUntil, String customerName, String createdByName, QuotationStatus status,
                              String currency, BigDecimal taxableAmount, BigDecimal totalTax, BigDecimal grandTotal) {
    }

    public record SalesRow(Long userId, String userName, String currency, long quotations, long quoted, long accepted,
                           long rejected, BigDecimal quotedValue, BigDecimal acceptedValue, BigDecimal winRatePercent) {
    }

    public record CustomerRow(Long customerId, String customerName, String currency, long quotations, long quoted,
                              long accepted, BigDecimal quotedValue, BigDecimal acceptedValue, LocalDate lastQuotationDate) {
    }

    public record MachineRow(Long machineId, String name, String categoryName, String currency, long quotations,
                             BigDecimal quantity, BigDecimal acceptedQuantity, BigDecimal taxableValue) {
    }

    public record TaxRow(String hsnCode, BigDecimal gstRate, String currency, long quotations, BigDecimal taxableAmount,
                         BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal totalTax) {
    }
}
