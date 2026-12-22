package com.textilequote.quotation;

import com.textilequote.audit.AuditService;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.sequence.DocumentSequenceService;
import com.textilequote.company.Company;
import com.textilequote.company.CompanyRepository;
import com.textilequote.company.CompanyService;
import com.textilequote.company.CompanySettings;
import com.textilequote.company.CompanySettingsRepository;
import com.textilequote.customer.Customer;
import com.textilequote.customer.CustomerService;
import com.textilequote.tax.PricingEngine;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class QuotationService {

    private static final Set<String> SORTABLE = Set.of("quotationNumber", "quotationDate", "grandTotal", "updatedAt",
            "customerName", "validUntil", "status");

    private final QuotationRepository repository;
    private final QuotationVersionRepository versionRepository;
    private final QuotationStatusHistoryRepository historyRepository;
    private final CompanyRepository companyRepository;
    private final CompanySettingsRepository settingsRepository;
    private final CustomerService customerService;
    private final QuotationAssembler assembler;
    private final QuotationMapper mapper;
    private final QuotationAccess access;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;
    private final EntityManager entityManager;
    private final Clock clock;

    public QuotationService(QuotationRepository repository, QuotationVersionRepository versionRepository,
                            QuotationStatusHistoryRepository historyRepository, CompanyRepository companyRepository,
                            CompanySettingsRepository settingsRepository, CustomerService customerService,
                            QuotationAssembler assembler, QuotationMapper mapper, QuotationAccess access,
                            DocumentSequenceService sequenceService, AuditService auditService,
                            EntityManager entityManager, Clock clock) {
        this.repository = repository;
        this.versionRepository = versionRepository;
        this.historyRepository = historyRepository;
        this.companyRepository = companyRepository;
        this.settingsRepository = settingsRepository;
        this.customerService = customerService;
        this.assembler = assembler;
        this.mapper = mapper;
        this.access = access;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
        this.entityManager = entityManager;
        this.clock = clock;
    }

    // ---- queries -------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResponse<QuotationDtos.QuotationSummary> search(String q, List<QuotationStatus> statuses,
                                                               Long customerId, Long createdBy, LocalDate from,
                                                               LocalDate to, int page, int size, String sort) {
        CurrentUser user = SecurityUtils.current();
        Long creator = createdBy;
        if (!user.has(PermissionCodes.VIEW_ALL_QUOTATIONS)) {
            if (!user.has(PermissionCodes.VIEW_OWN_QUOTATIONS)) {
                throw new AccessDeniedException("Not allowed to view quotations");
            }
            creator = user.userId();
        }
        Set<QuotationStatus> statusSet = statuses == null || statuses.isEmpty()
                ? EnumSet.allOf(QuotationStatus.class) : EnumSet.copyOf(statuses);
        var result = repository.search(user.companyId(), q == null || q.isBlank() ? null : q.trim(), statusSet,
                customerId, creator, from, to, PageRequests.of(page, size, sort, SORTABLE, "updatedAt"));
        return new PageResponse<>(mapper.toSummaries(result.getContent()), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public Quotation findVisible(Long id) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = repository.findByIdAndCompanyId(id, user.companyId())
                .orElseThrow(() -> new NotFoundException("Quotation", id));
        if (!access.canView(q, user)) {
            // do not reveal that a colleague's quotation exists
            throw new NotFoundException("Quotation", id);
        }
        return q;
    }

    public QuotationVersion currentVersion(Quotation q) {
        return versionRepository.findByQuotationIdAndVersionNo(q.getId(), q.getCurrentVersionNo())
                .orElseThrow(() -> new IllegalStateException("Missing current version of quotation " + q.getId()));
    }

    @Transactional(readOnly = true)
    public QuotationDtos.QuotationResponse get(Long id) {
        Quotation q = findVisible(id);
        return response(q, currentVersion(q));
    }

    @Transactional(readOnly = true)
    public QuotationDtos.VersionResponse getVersion(Long id, int versionNo) {
        Quotation q = findVisible(id);
        return mapper.toVersion(versionRepository.findByQuotationIdAndVersionNo(q.getId(), versionNo)
                .orElseThrow(() -> new NotFoundException("Quotation version", (long) versionNo)));
    }

    @Transactional(readOnly = true)
    public List<QuotationDtos.HistoryEntry> history(Long id) {
        Quotation q = findVisible(id);
        List<QuotationStatusHistory> rows = historyRepository.findByQuotationIdOrderByCreatedAtAscIdAsc(q.getId());
        Map<Long, String> names = mapper.userNames(rows.stream().map(QuotationStatusHistory::getChangedBy)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        return rows.stream().map(h -> new QuotationDtos.HistoryEntry(h.getFromStatus(), h.getToStatus(),
                h.getVersionNo(), h.getChangedBy() == null ? null : new QuotationDtos.Ref(h.getChangedBy(),
                names.get(h.getChangedBy())), h.getComment(), h.getCreatedAt())).toList();
    }

    @Transactional(readOnly = true)
    public QuotationDtos.Defaults defaults(Long customerId) {
        Company company = company();
        CompanySettings settings = settings(company.getId());
        PricingEngine.SupplyType supplyType = PricingEngine.SupplyType.DOMESTIC;
        if (customerId != null) {
            supplyType = QuotationAssembler.defaultSupplyType(customerService.find(customerId));
        }
        LocalDate today = LocalDate.now(clock);
        boolean registered = company.getGstin() != null && !company.getGstin().isBlank();
        return new QuotationDtos.Defaults(today, today.plusDays(settings.getDefaultValidityDays()),
                company.getDefaultCurrency(), settings.getDefaultTemplateCode(), settings.isRoundOffEnabled(),
                settings.isApprovalRequired(), supplyType, company.getStateCode(), registered,
                settings.getDefaultPaymentTerms(), settings.getDefaultDeliveryTerms(),
                settings.getDefaultWarrantyTerms(), settings.getDefaultInstallationTerms(),
                settings.getDefaultOtherConditions());
    }

    // ---- calculation & drafts ------------------------------------------------------------------

    /** Stateless preview: resolves and prices the request exactly like a save would, without persisting. */
    @Transactional(readOnly = true)
    public QuotationDtos.VersionResponse calculate(QuotationDtos.QuotationRequest r, Long quotationId) {
        Company company = company();
        QuotationVersion existing = null;
        if (quotationId != null) {
            existing = currentVersion(findVisible(quotationId));
        }
        Customer customer = customerService.find(r.customerId());
        QuotationVersion v = new QuotationVersion();
        v.setCompanyId(company.getId());
        v.setVersionNo(existing == null ? 1 : existing.getVersionNo());
        assembler.populate(v, r, context(company, customer, existing));
        return mapper.toVersion(v);
    }

    @Transactional
    public QuotationDtos.QuotationResponse create(QuotationDtos.QuotationRequest r) {
        CurrentUser user = SecurityUtils.current();
        Company company = company();
        CompanySettings settings = settings(company.getId());
        Customer customer = customerService.find(r.customerId());
        if (customer.getStatus() != RecordStatus.ACTIVE) {
            throw BusinessException.field("customerId", "The customer is inactive");
        }
        QuotationVersion v = new QuotationVersion();
        v.setCompanyId(company.getId());
        v.setVersionNo(1);
        v.setCreatedBy(user.userId());
        assembler.populate(v, r, context(company, customer, null));

        int year = v.getQuotationDate().getYear();
        long seq = sequenceService.next(company.getId(), "QUOTATION", year, settings.getQuotationStartSequence());
        Quotation q = new Quotation();
        q.setCompanyId(company.getId());
        q.setQuotationNumber(settings.getQuotationPrefix() + "-" + year + "-"
                + String.format("%0" + settings.getQuotationSequenceDigits() + "d", seq));
        q.setSequenceYear(year);
        q.setCreatedBy(user.userId());
        q.setCurrentVersionNo(1);
        q.setStatusChangedAt(Instant.now());
        syncHeader(q, v);
        repository.save(q);
        v.setQuotation(q);
        versionRepository.save(v);
        recordStatus(q, null, QuotationStatus.DRAFT, user.userId(), null);
        auditService.record("QUOTATION", q.getId(), "CREATED",
                Map.of("number", q.getQuotationNumber(), "grandTotal", v.getGrandTotal()));
        return response(q, v);
    }

    @Transactional
    public QuotationDtos.QuotationResponse update(Long id, QuotationDtos.QuotationRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = lockVisible(id);
        CompanyService.checkVersion(r.version(), q.getVersion(), Quotation.class);
        if (!access.canEdit(q, user)) {
            throw q.getStatus() == QuotationStatus.DRAFT
                    ? new AccessDeniedException("You cannot edit this quotation")
                    : BusinessException.conflict("Only draft quotations can be edited; this one is " + q.getStatus());
        }
        QuotationVersion v = currentVersion(q);
        if (v.isLocked()) {
            throw BusinessException.conflict("This version has been issued and can no longer change. Create a revision instead.");
        }
        Company company = company();
        Customer customer = customerService.find(r.customerId());
        if (customer.getStatus() != RecordStatus.ACTIVE && !customer.getId().equals(v.getCustomerId())) {
            throw BusinessException.field("customerId", "The customer is inactive");
        }
        assembler.populate(v, r, context(company, customer, v));
        syncHeader(q, v);
        entityManager.lock(q, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        repository.flush();
        auditService.record("QUOTATION", q.getId(), "UPDATED",
                Map.of("versionNo", v.getVersionNo(), "grandTotal", v.getGrandTotal()));
        return response(q, v);
    }

    // ---- helpers shared with the workflow service -----------------------------------------------

    Quotation lockVisible(Long id) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = repository.lockByIdAndCompanyId(id, user.companyId())
                .orElseThrow(() -> new NotFoundException("Quotation", id));
        if (!access.canView(q, user)) {
            throw new NotFoundException("Quotation", id);
        }
        return q;
    }

    static void syncHeader(Quotation q, QuotationVersion v) {
        q.setCustomerId(v.getCustomerId());
        q.setCustomerName(v.getCustomerName());
        q.setQuotationDate(v.getQuotationDate());
        q.setValidUntil(v.getValidUntil());
        q.setCurrency(v.getCurrency());
        q.setGrandTotal(v.getGrandTotal());
    }

    void recordStatus(Quotation q, QuotationStatus from, QuotationStatus to, Long userId, String comment) {
        QuotationStatusHistory h = new QuotationStatusHistory();
        h.setCompanyId(q.getCompanyId());
        h.setQuotationId(q.getId());
        h.setVersionNo(q.getCurrentVersionNo());
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(userId);
        h.setComment(comment);
        historyRepository.save(h);
    }

    QuotationDtos.QuotationResponse response(Quotation q, QuotationVersion current) {
        return mapper.toResponse(q, current, versionRepository.findByQuotationIdOrderByVersionNoDesc(q.getId()),
                SecurityUtils.current(), settings(q.getCompanyId()).isApprovalRequired());
    }

    Company company() {
        return companyRepository.findById(SecurityUtils.companyId()).orElseThrow();
    }

    CompanySettings settings(Long companyId) {
        return settingsRepository.findByCompanyId(companyId).orElseThrow();
    }

    private QuotationAssembler.Context context(Company company, Customer customer, QuotationVersion existing) {
        Set<Long> machines = existing == null ? Set.of() : existing.getItems().stream()
                .map(QuotationItem::getMachineId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> accessories = existing == null ? Set.of() : existing.getItems().stream()
                .map(QuotationItem::getAccessoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        return new QuotationAssembler.Context(company, settings(company.getId()), customer, machines, accessories);
    }
}
