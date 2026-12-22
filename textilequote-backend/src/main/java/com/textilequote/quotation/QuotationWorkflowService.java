package com.textilequote.quotation;

import com.textilequote.audit.AuditService;
import com.textilequote.auth.MailService;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.PermissionCodes;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.util.Hashing;
import com.textilequote.company.Company;
import com.textilequote.company.CompanySettings;
import com.textilequote.user.User;
import com.textilequote.user.UserRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Status transitions, approvals, issuing (freezing) and revisions of quotations. */
@Service
public class QuotationWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(QuotationWorkflowService.class);

    private final QuotationService quotationService;
    private final QuotationRepository repository;
    private final QuotationVersionRepository versionRepository;
    private final QuotationApprovalRepository approvalRepository;
    private final QuotationTemplateService templateService;
    private final QuotationSnapshotBuilder snapshotBuilder;
    private final QuotationAccess access;
    private final QuotationMapper mapper;
    private final UserRepository userRepository;
    private final MailService mailService;
    private final AuditService auditService;
    private final ObjectProvider<IssuedQuotationListener> issuedListeners;
    private final Clock clock;
    private final String frontendUrl;

    public QuotationWorkflowService(QuotationService quotationService, QuotationRepository repository,
                                    QuotationVersionRepository versionRepository,
                                    QuotationApprovalRepository approvalRepository,
                                    QuotationTemplateService templateService, QuotationSnapshotBuilder snapshotBuilder,
                                    QuotationAccess access, QuotationMapper mapper, UserRepository userRepository,
                                    MailService mailService, AuditService auditService,
                                    ObjectProvider<IssuedQuotationListener> issuedListeners, Clock clock,
                                    @Value("${app.frontend-url}") String frontendUrl) {
        this.quotationService = quotationService;
        this.repository = repository;
        this.versionRepository = versionRepository;
        this.approvalRepository = approvalRepository;
        this.templateService = templateService;
        this.snapshotBuilder = snapshotBuilder;
        this.access = access;
        this.mapper = mapper;
        this.userRepository = userRepository;
        this.mailService = mailService;
        this.auditService = auditService;
        this.issuedListeners = issuedListeners;
        this.clock = clock;
        this.frontendUrl = frontendUrl;
    }

    public record SubmitRequest(Long approverId, @Size(max = 2000) String comment) {
    }

    public record CommentRequest(@Size(max = 2000) String comment) {
    }

    public record ReasonRequest(@NotBlank(message = "A reason is required") @Size(max = 2000) String reason) {
    }

    public record StatusRequest(@NotNull QuotationStatus status, @Size(max = 2000) String comment) {
    }

    public record ApprovalResponse(Long id, Long quotationId, String quotationNumber, String customerName,
                                   String currency, java.math.BigDecimal grandTotal, int versionNo,
                                   QuotationApproval.Status status, QuotationDtos.Ref submittedBy,
                                   String submitComment, QuotationDtos.Ref approver, QuotationDtos.Ref decidedBy,
                                   Instant decidedAt, String decisionComment, Instant submittedAt,
                                   boolean canDecide) {
    }

    // ---- approval ------------------------------------------------------------------------------

    @Transactional
    public QuotationDtos.QuotationResponse submit(Long id, SubmitRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        requireStatus(q, QuotationStatus.DRAFT, "submitted for approval");
        if (!access.canSubmit(q, user)) {
            throw new AccessDeniedException("You cannot submit this quotation");
        }
        QuotationVersion v = quotationService.currentVersion(q);
        requireIssuable(v);
        User approver = null;
        if (r != null && r.approverId() != null) {
            approver = userRepository.findByIdAndCompanyId(r.approverId(), user.companyId())
                    .filter(u -> u.getStatus() == RecordStatus.ACTIVE)
                    .filter(u -> u.getRole().getPermissions().stream()
                            .anyMatch(p -> p.getCode().equals(PermissionCodes.APPROVE_QUOTATIONS)))
                    .orElseThrow(() -> BusinessException.field("approverId", "Choose an active user who can approve quotations"));
            if (approver.getId().equals(q.getCreatedBy())) {
                throw BusinessException.field("approverId", "The quotation's creator cannot approve it");
            }
        }
        QuotationApproval a = new QuotationApproval();
        a.setCompanyId(q.getCompanyId());
        a.setQuotationId(q.getId());
        a.setVersionId(v.getId());
        a.setSubmittedBy(user.userId());
        a.setSubmitComment(r == null ? null : blank(r.comment()));
        a.setApproverId(approver == null ? null : approver.getId());
        approvalRepository.save(a);
        transition(q, QuotationStatus.PENDING_APPROVAL, user.userId(), a.getSubmitComment());
        auditService.record("QUOTATION", q.getId(), "SUBMITTED_FOR_APPROVAL",
                approver == null ? Map.of() : Map.of("approverId", approver.getId()));

        List<User> recipients = approver != null ? List.of(approver)
                : userRepository.findActiveWithPermission(q.getCompanyId(), PermissionCodes.APPROVE_QUOTATIONS).stream()
                .filter(u -> !u.getId().equals(q.getCreatedBy())).toList();
        String link = frontendUrl + "/quotations/" + q.getId();
        String subject = "Approval requested: " + q.getQuotationNumber();
        String body = user.fullName() + " submitted quotation " + q.getQuotationNumber() + " for " + q.getCustomerName()
                + " (" + q.getCurrency() + " " + q.getGrandTotal().toPlainString() + ") for approval.\n\nReview it: " + link;
        recipients.forEach(u -> afterCommit(() -> mailService.send(u.getEmail(), subject, body)));
        return quotationService.response(q, v);
    }

    @Transactional
    public QuotationDtos.QuotationResponse withdraw(Long id, CommentRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        requireStatus(q, QuotationStatus.PENDING_APPROVAL, "withdrawn");
        if (!access.own(q, user) && !user.has(PermissionCodes.UPDATE_ALL_DRAFTS)) {
            throw new AccessDeniedException("Only the creator can withdraw the approval request");
        }
        approvalRepository.findFirstByQuotationIdAndStatus(q.getId(), QuotationApproval.Status.PENDING).ifPresent(a -> {
            a.setStatus(QuotationApproval.Status.WITHDRAWN);
            a.setDecidedBy(user.userId());
            a.setDecidedAt(Instant.now());
            a.setDecisionComment(r == null ? null : blank(r.comment()));
        });
        transition(q, QuotationStatus.DRAFT, user.userId(), r == null ? "Approval request withdrawn" : blank(r.comment()));
        auditService.record("QUOTATION", q.getId(), "APPROVAL_WITHDRAWN");
        return quotationService.response(q, quotationService.currentVersion(q));
    }

    @Transactional
    public QuotationDtos.QuotationResponse approve(Long approvalId, CommentRequest r) {
        return decide(approvalId, true, r == null ? null : blank(r.comment()));
    }

    @Transactional
    public QuotationDtos.QuotationResponse reject(Long approvalId, ReasonRequest r) {
        return decide(approvalId, false, r.reason().trim());
    }

    private QuotationDtos.QuotationResponse decide(Long approvalId, boolean approve, String comment) {
        CurrentUser user = SecurityUtils.current();
        QuotationApproval a = approvalRepository.findByIdAndCompanyId(approvalId, user.companyId())
                .orElseThrow(() -> new NotFoundException("Approval", approvalId));
        Quotation q = quotationService.lockVisible(a.getQuotationId());
        if (a.getStatus() != QuotationApproval.Status.PENDING || q.getStatus() != QuotationStatus.PENDING_APPROVAL) {
            throw BusinessException.conflict("This approval request has already been decided");
        }
        if (access.own(q, user)) {
            throw new AccessDeniedException("You cannot approve or reject your own quotation");
        }
        if (!access.canApprove(q, user)) {
            throw new AccessDeniedException("You cannot decide this approval");
        }
        a.setStatus(approve ? QuotationApproval.Status.APPROVED : QuotationApproval.Status.REJECTED);
        a.setDecidedBy(user.userId());
        a.setDecidedAt(Instant.now());
        a.setDecisionComment(comment);
        transition(q, approve ? QuotationStatus.APPROVED : QuotationStatus.DRAFT, user.userId(),
                approve ? comment : "Rejected: " + comment);
        auditService.record("QUOTATION", q.getId(), approve ? "APPROVED" : "APPROVAL_REJECTED",
                comment == null ? Map.of() : Map.of("comment", comment));
        userRepository.findById(q.getCreatedBy()).ifPresent(creator -> {
            String subject = (approve ? "Approved: " : "Changes requested: ") + q.getQuotationNumber();
            String body = user.fullName() + (approve ? " approved " : " rejected ") + "quotation " + q.getQuotationNumber()
                    + (comment == null ? "." : ":\n\n" + comment) + "\n\n" + frontendUrl + "/quotations/" + q.getId();
            afterCommit(() -> mailService.send(creator.getEmail(), subject, body));
        });
        return quotationService.response(q, quotationService.currentVersion(q));
    }

    @Transactional(readOnly = true)
    public PageResponse<ApprovalResponse> approvals(QuotationApproval.Status status, int page, int size) {
        CurrentUser user = SecurityUtils.current();
        var pageable = PageRequests.of(page, size, "createdAt,desc", Set.of("createdAt"), "createdAt");
        var result = status == null ? approvalRepository.findByCompanyId(user.companyId(), pageable)
                : approvalRepository.findByCompanyIdAndStatus(user.companyId(), status, pageable);
        return new PageResponse<>(toApprovals(result.getContent(), user), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public List<ApprovalResponse> approvalsOf(Long quotationId) {
        Quotation q = quotationService.findVisible(quotationId);
        return toApprovals(approvalRepository.findByQuotationIdOrderByCreatedAtDescIdDesc(q.getId()), SecurityUtils.current());
    }

    private List<ApprovalResponse> toApprovals(List<QuotationApproval> list, CurrentUser user) {
        Map<Long, Quotation> quotations = repository.findAllById(list.stream().map(QuotationApproval::getQuotationId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(Quotation::getId, x -> x));
        Map<Long, Integer> versionNos = versionRepository.findAllById(list.stream().map(QuotationApproval::getVersionId)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(QuotationVersion::getId, QuotationVersion::getVersionNo));
        Map<Long, String> names = mapper.userNames(list.stream()
                .flatMap(a -> Stream.of(a.getSubmittedBy(), a.getApproverId(), a.getDecidedBy()))
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        return list.stream().map(a -> {
            Quotation q = quotations.get(a.getQuotationId());
            return new ApprovalResponse(a.getId(), q.getId(), q.getQuotationNumber(), q.getCustomerName(),
                    q.getCurrency(), q.getGrandTotal(), versionNos.getOrDefault(a.getVersionId(), 0), a.getStatus(),
                    ref(a.getSubmittedBy(), names), a.getSubmitComment(), ref(a.getApproverId(), names),
                    ref(a.getDecidedBy(), names), a.getDecidedAt(), a.getDecisionComment(), a.getCreatedAt(),
                    a.getStatus() == QuotationApproval.Status.PENDING && access.canApprove(q, user));
        }).toList();
    }

    // ---- issue, send, outcome ------------------------------------------------------------------

    @Transactional
    public QuotationDtos.QuotationResponse issue(Long id) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        if (q.getStatus() != QuotationStatus.DRAFT && q.getStatus() != QuotationStatus.APPROVED) {
            throw BusinessException.conflict("Only draft or approved quotations can be issued; this one is " + q.getStatus());
        }
        CompanySettings settings = quotationService.settings(q.getCompanyId());
        if (!access.canIssue(q, user, settings.isApprovalRequired())) {
            throw new AccessDeniedException(q.getStatus() == QuotationStatus.DRAFT && settings.isApprovalRequired()
                    ? "This quotation needs approval before it can be issued" : "You cannot issue this quotation");
        }
        QuotationVersion v = quotationService.currentVersion(q);
        requireIssuable(v);
        Company company = quotationService.company();
        QuotationTemplate template = templateService.byCode(q.getCompanyId(), v.getTemplateCode());
        String issuedBy = userRepository.findById(user.userId()).map(User::getFullName).orElse(user.fullName());
        boolean direct = q.getStatus() == QuotationStatus.DRAFT;

        v.setIssuedBy(user.userId());
        v.setIssuedAt(Instant.now());
        v.setLocked(true);
        String snapshot = snapshotBuilder.build(q, v, company, template, issuedBy);
        v.setSnapshotJson(snapshot);
        v.setSnapshotSha256(Hashing.sha256Hex(snapshot));
        versionRepository.saveAndFlush(v);
        transition(q, QuotationStatus.ISSUED, user.userId(),
                direct && settings.isApprovalRequired() ? "Issued directly by an approver" : null);
        auditService.record("QUOTATION", q.getId(), "ISSUED",
                Map.of("versionNo", v.getVersionNo(), "grandTotal", v.getGrandTotal(), "snapshotSha256", v.getSnapshotSha256()));
        issuedListeners.orderedStream().forEach(l -> l.onIssued(q, v));
        return quotationService.response(q, v);
    }

    @Transactional
    public QuotationDtos.QuotationResponse changeStatus(Long id, StatusRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        QuotationStatus target = r.status();
        String comment = blank(r.comment());
        switch (target) {
            case SENT -> {
                requireStatus(q, QuotationStatus.ISSUED, "marked as sent");
                if (!access.canMarkSent(q, user)) {
                    throw new AccessDeniedException("You cannot update this quotation");
                }
            }
            case VIEWED -> {
                requireStatus(q, QuotationStatus.SENT, "marked as viewed");
                if (!access.canRecordOutcome(q, user)) {
                    throw new AccessDeniedException("You cannot update this quotation");
                }
            }
            case ACCEPTED, REJECTED -> {
                if (!QuotationStatus.OPEN_WITH_CUSTOMER.contains(q.getStatus())) {
                    throw BusinessException.conflict("Only issued, sent or viewed quotations can be accepted or rejected");
                }
                if (!access.canRecordOutcome(q, user)) {
                    throw new AccessDeniedException("You cannot update this quotation");
                }
                if (target == QuotationStatus.REJECTED && comment == null) {
                    throw BusinessException.field("comment", "Record why the customer rejected the quotation");
                }
            }
            default -> throw BusinessException.field("status", "Use the dedicated action for " + target);
        }
        transition(q, target, user.userId(), comment);
        auditService.record("QUOTATION", q.getId(), "STATUS_" + target, comment == null ? Map.of() : Map.of("comment", comment));
        return quotationService.response(q, quotationService.currentVersion(q));
    }

    /** Marks a sent quotation as viewed when the customer opens the share link (no user context). */
    @Transactional
    public void markViewedBySystem(Long quotationId) {
        repository.findById(quotationId).filter(q -> q.getStatus() == QuotationStatus.SENT).ifPresent(q -> {
            transition(q, QuotationStatus.VIEWED, null, "Opened by the customer via share link");
            auditService.record(q.getCompanyId(), null, "QUOTATION", q.getId(), "VIEWED_BY_CUSTOMER", Map.of());
        });
    }

    @Transactional
    public QuotationDtos.QuotationResponse cancel(Long id, ReasonRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        if (QuotationStatus.TERMINAL.contains(q.getStatus())) {
            throw BusinessException.conflict("This quotation is already " + q.getStatus());
        }
        if (!access.canCancel(q, user)) {
            throw new AccessDeniedException("You cannot cancel this quotation");
        }
        approvalRepository.findFirstByQuotationIdAndStatus(q.getId(), QuotationApproval.Status.PENDING).ifPresent(a -> {
            a.setStatus(QuotationApproval.Status.WITHDRAWN);
            a.setDecidedBy(user.userId());
            a.setDecidedAt(Instant.now());
            a.setDecisionComment("Quotation cancelled");
        });
        transition(q, QuotationStatus.CANCELLED, user.userId(), r.reason().trim());
        auditService.record("QUOTATION", q.getId(), "CANCELLED", Map.of("reason", r.reason().trim()));
        return quotationService.response(q, quotationService.currentVersion(q));
    }

    // ---- revisions -----------------------------------------------------------------------------

    /** Copies the latest (issued) version into a new editable draft version; older versions stay untouched. */
    @Transactional
    public QuotationDtos.QuotationResponse revise(Long id, CommentRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.lockVisible(id);
        if (!QuotationStatus.REVISABLE.contains(q.getStatus())) {
            throw BusinessException.conflict("Only issued, sent, viewed, rejected or expired quotations can be revised");
        }
        if (!access.canRevise(q, user)) {
            throw new AccessDeniedException("You cannot revise this quotation");
        }
        QuotationVersion src = quotationService.currentVersion(q);
        CompanySettings settings = quotationService.settings(q.getCompanyId());
        QuotationVersion v = copy(src, user.userId());
        LocalDate today = LocalDate.now(clock);
        v.setQuotationDate(today);
        v.setValidUntil(today.plusDays(settings.getDefaultValidityDays()));
        v.setVersionNo(src.getVersionNo() + 1);
        v.setQuotation(q);
        versionRepository.save(v);
        q.setCurrentVersionNo(v.getVersionNo());
        QuotationService.syncHeader(q, v);
        transition(q, QuotationStatus.DRAFT, user.userId(),
                "Revision V" + v.getVersionNo() + " created" + (r == null || blank(r.comment()) == null ? "" : ": " + r.comment().trim()));
        auditService.record("QUOTATION", q.getId(), "REVISED", Map.of("fromVersion", src.getVersionNo(), "toVersion", v.getVersionNo()));
        return quotationService.response(q, v);
    }

    private static QuotationVersion copy(QuotationVersion s, Long userId) {
        QuotationVersion v = new QuotationVersion();
        v.setCompanyId(s.getCompanyId());
        v.setCreatedBy(userId);
        v.setSubject(s.getSubject());
        v.setReference(s.getReference());
        v.setCurrency(s.getCurrency());
        v.setTemplateCode(s.getTemplateCode());
        v.setCustomerId(s.getCustomerId());
        v.setCustomerName(s.getCustomerName());
        v.setCustomerCode(s.getCustomerCode());
        v.setCustomerGstin(s.getCustomerGstin());
        v.setCustomerContactPerson(s.getCustomerContactPerson());
        v.setCustomerMobile(s.getCustomerMobile());
        v.setCustomerEmail(s.getCustomerEmail());
        v.setCustomerStateCode(s.getCustomerStateCode());
        v.setCustomerCountryCode(s.getCustomerCountryCode());
        v.setBillingAddressId(s.getBillingAddressId());
        v.setBillingAddress(s.getBillingAddress());
        v.setBillingStateCode(s.getBillingStateCode());
        v.setShippingAddressId(s.getShippingAddressId());
        v.setShippingAddress(s.getShippingAddress());
        v.setShippingStateCode(s.getShippingStateCode());
        v.setSupplyType(s.getSupplyType());
        v.setTaxTreatment(s.getTaxTreatment());
        v.setSupplierStateCode(s.getSupplierStateCode());
        v.setPlaceOfSupplyStateCode(s.getPlaceOfSupplyStateCode());
        v.setDocumentDiscountType(s.getDocumentDiscountType());
        v.setDocumentDiscountValue(s.getDocumentDiscountValue());
        v.setRoundOffEnabled(s.isRoundOffEnabled());
        v.setPaymentTerms(s.getPaymentTerms());
        v.setDeliveryTerms(s.getDeliveryTerms());
        v.setWarrantyTerms(s.getWarrantyTerms());
        v.setInstallationTerms(s.getInstallationTerms());
        v.setValidityTerms(s.getValidityTerms());
        v.setOtherConditions(s.getOtherConditions());
        v.setCustomerNotes(s.getCustomerNotes());
        v.setInternalNotes(s.getInternalNotes());
        v.setSubTotal(s.getSubTotal());
        v.setItemDiscountTotal(s.getItemDiscountTotal());
        v.setDocumentDiscountTotal(s.getDocumentDiscountTotal());
        v.setTaxableAmount(s.getTaxableAmount());
        v.setCgstTotal(s.getCgstTotal());
        v.setSgstTotal(s.getSgstTotal());
        v.setIgstTotal(s.getIgstTotal());
        v.setTotalTax(s.getTotalTax());
        v.setRoundOff(s.getRoundOff());
        v.setGrandTotal(s.getGrandTotal());
        for (QuotationItem si : s.getItems()) {
            QuotationItem i = new QuotationItem();
            i.setCompanyId(si.getCompanyId());
            i.setQuotationVersion(v);
            i.setLineNo(si.getLineNo());
            i.setItemType(si.getItemType());
            i.setMachineId(si.getMachineId());
            i.setAccessoryId(si.getAccessoryId());
            i.setChargeType(si.getChargeType());
            i.setItemCode(si.getItemCode());
            i.setName(si.getName());
            i.setDescription(si.getDescription());
            i.setBrand(si.getBrand());
            i.setModelNumber(si.getModelNumber());
            i.setCategoryName(si.getCategoryName());
            i.setHsnCode(si.getHsnCode());
            i.setUnit(si.getUnit());
            i.setWarrantyText(si.getWarrantyText());
            i.setImageFileId(si.getImageFileId());
            i.setShowSpecs(si.isShowSpecs());
            i.setQuantity(si.getQuantity());
            i.setCataloguePrice(si.getCataloguePrice());
            i.setUnitPrice(si.getUnitPrice());
            i.setPricingType(si.getPricingType());
            i.setDiscountType(si.getDiscountType());
            i.setDiscountValue(si.getDiscountValue());
            i.setGstClassification(si.getGstClassification());
            i.setGstRate(si.getGstRate());
            i.setGrossAmount(si.getGrossAmount());
            i.setItemDiscountAmount(si.getItemDiscountAmount());
            i.setDocumentDiscountAmount(si.getDocumentDiscountAmount());
            i.setTaxableAmount(si.getTaxableAmount());
            i.setCgstRate(si.getCgstRate());
            i.setCgstAmount(si.getCgstAmount());
            i.setSgstRate(si.getSgstRate());
            i.setSgstAmount(si.getSgstAmount());
            i.setIgstRate(si.getIgstRate());
            i.setIgstAmount(si.getIgstAmount());
            i.setTotalAmount(si.getTotalAmount());
            for (QuotationItemSpec ss : si.getSpecs()) {
                QuotationItemSpec spec = new QuotationItemSpec();
                spec.setCompanyId(ss.getCompanyId());
                spec.setItem(i);
                spec.setLabel(ss.getLabel());
                spec.setValue(ss.getValue());
                spec.setDisplayOrder(ss.getDisplayOrder());
                i.getSpecs().add(spec);
            }
            v.getItems().add(i);
        }
        return v;
    }

    // ---- expiry --------------------------------------------------------------------------------

    /** Expires issued/sent/viewed quotations whose validity ended before {@code today}. Runs as a system job. */
    @Transactional
    public int expireOverdue(LocalDate today) {
        List<Quotation> overdue = repository.findExpired(EnumSet.of(QuotationStatus.ISSUED, QuotationStatus.SENT,
                QuotationStatus.VIEWED), today);
        for (Quotation q : overdue) {
            transition(q, QuotationStatus.EXPIRED, null, "Validity ended on " + q.getValidUntil());
            auditService.record(q.getCompanyId(), null, "QUOTATION", q.getId(), "EXPIRED",
                    Map.of("validUntil", q.getValidUntil().toString()));
        }
        if (!overdue.isEmpty()) {
            log.info("Expired {} quotation(s)", overdue.size());
        }
        return overdue.size();
    }

    // ---- helpers -------------------------------------------------------------------------------

    private void transition(Quotation q, QuotationStatus to, Long userId, String comment) {
        QuotationStatus from = q.getStatus();
        q.setStatus(to);
        q.setStatusChangedAt(Instant.now());
        repository.save(q);
        quotationService.recordStatus(q, from, to, userId, comment);
    }

    private static void requireStatus(Quotation q, QuotationStatus expected, String action) {
        if (q.getStatus() != expected) {
            throw BusinessException.conflict("A " + q.getStatus().name().toLowerCase().replace('_', ' ')
                    + " quotation cannot be " + action);
        }
    }

    private void requireIssuable(QuotationVersion v) {
        if (v.getItems().isEmpty()) {
            throw new BusinessException("Add at least one item before continuing");
        }
        if (v.getItems().stream().noneMatch(i -> i.getItemType().isGoods())) {
            throw new BusinessException("A quotation needs at least one machine or accessory");
        }
        if (v.getValidUntil() != null && v.getValidUntil().isBefore(LocalDate.now(clock))) {
            throw BusinessException.field("validUntil", "The validity date has passed; update it before continuing");
        }
    }

    private static QuotationDtos.Ref ref(Long id, Map<Long, String> names) {
        return id == null ? null : new QuotationDtos.Ref(id, names.get(id));
    }

    private static void afterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        task.run();
                    } catch (RuntimeException e) {
                        log.warn("Notification failed: {}", e.getMessage());
                    }
                }
            });
        } else {
            task.run();
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
