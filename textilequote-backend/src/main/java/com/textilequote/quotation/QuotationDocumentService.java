package com.textilequote.quotation;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.util.Hashing;
import com.textilequote.file.FileCategory;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.file.StoredFileRepository;
import com.textilequote.pdf.PdfFormat;
import com.textilequote.pdf.PdfRenderer;
import com.textilequote.tax.PricingEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Generates quotation PDFs. Issued versions are rendered once, from their frozen snapshot, stored as
 * QUOTATION_PDF files with a SHA-256 and served from storage afterwards (never regenerated). Drafts
 * can be previewed with a DRAFT watermark; previews are not stored.
 */
@Service
public class QuotationDocumentService implements IssuedQuotationListener {

    private static final Logger log = LoggerFactory.getLogger(QuotationDocumentService.class);
    private static final int MAX_SHARE_DAYS = 30;

    static final Map<PricingEngine.SupplyType, String> SUPPLY_LABELS = Map.of(
            PricingEngine.SupplyType.DOMESTIC, "Domestic supply",
            PricingEngine.SupplyType.SEZ_WITH_PAYMENT, "Supply to SEZ with payment of IGST",
            PricingEngine.SupplyType.SEZ_WITHOUT_PAYMENT, "Supply to SEZ under LUT without payment of IGST",
            PricingEngine.SupplyType.EXPORT_WITH_PAYMENT, "Export with payment of IGST",
            PricingEngine.SupplyType.EXPORT_WITHOUT_PAYMENT, "Export under LUT without payment of IGST");
    static final Map<PricingEngine.TaxTreatment, String> TREATMENT_LABELS = Map.of(
            PricingEngine.TaxTreatment.INTRA_STATE, "Intra-state: CGST + SGST",
            PricingEngine.TaxTreatment.INTER_STATE, "Inter-state: IGST",
            PricingEngine.TaxTreatment.IGST, "IGST",
            PricingEngine.TaxTreatment.ZERO_RATED_LUT, "Zero-rated supply (LUT)",
            PricingEngine.TaxTreatment.UNREGISTERED_SUPPLIER, "GST not charged (supplier not registered)");

    public record DocumentResponse(Long id, int versionNo, String templateCode, String sha256, Instant createdAt,
                                   boolean shared, Instant shareExpiresAt) {
    }

    public record ShareRequest(Integer versionNo, Integer days) {
    }

    public record ShareResponse(String url, Instant expiresAt, int versionNo) {
    }

    public record Pdf(byte[] content, String fileName) {
    }

    private final QuotationService quotationService;
    private final QuotationVersionRepository versionRepository;
    private final QuotationDocumentRepository documentRepository;
    private final QuotationTemplateService templateService;
    private final QuotationSnapshotBuilder snapshotBuilder;
    private final QuotationAccess access;
    private final QuotationWorkflowService workflowService;
    private final FileService fileService;
    private final StoredFileRepository fileRepository;
    private final PdfRenderer renderer;
    private final AuditService auditService;
    private final String publicBaseUrl;

    public QuotationDocumentService(QuotationService quotationService, QuotationVersionRepository versionRepository,
                                    QuotationDocumentRepository documentRepository,
                                    QuotationTemplateService templateService, QuotationSnapshotBuilder snapshotBuilder,
                                    QuotationAccess access, @org.springframework.context.annotation.Lazy QuotationWorkflowService workflowService,
                                    FileService fileService, StoredFileRepository fileRepository, PdfRenderer renderer,
                                    AuditService auditService,
                                    @Value("${app.storage.public-base-url}") String publicBaseUrl) {
        this.quotationService = quotationService;
        this.versionRepository = versionRepository;
        this.documentRepository = documentRepository;
        this.templateService = templateService;
        this.snapshotBuilder = snapshotBuilder;
        this.access = access;
        this.workflowService = workflowService;
        this.fileService = fileService;
        this.fileRepository = fileRepository;
        this.renderer = renderer;
        this.auditService = auditService;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    // ---- generation ----------------------------------------------------------------------------

    /** Renders and stores the PDF inside the issue transaction: issuing fails if the PDF cannot be produced. */
    @Override
    public void onIssued(Quotation q, QuotationVersion v) {
        store(q, v, v.getIssuedBy());
    }

    private QuotationDocument store(Quotation q, QuotationVersion v, Long userId) {
        if (!v.isLocked() || v.getSnapshotJson() == null) {
            throw new IllegalStateException("Only issued versions get a stored PDF");
        }
        if (!Hashing.sha256Hex(v.getSnapshotJson()).equals(v.getSnapshotSha256())) {
            throw new IllegalStateException("Snapshot integrity check failed for quotation " + q.getId());
        }
        var snapshot = snapshotBuilder.read(v.getSnapshotJson());
        byte[] pdf = render(q.getCompanyId(), snapshot, false);
        StoredFile file = fileService.store(q.getCompanyId(), userId, pdf, fileName(q.getQuotationNumber(), v.getVersionNo()),
                FileCategory.QUOTATION_PDF);
        QuotationDocument d = new QuotationDocument();
        d.setCompanyId(q.getCompanyId());
        d.setQuotationId(q.getId());
        d.setVersionId(v.getId());
        d.setFileId(file.getId());
        d.setTemplateCode(snapshot.version().templateCode());
        d.setSha256(file.getSha256());
        d.setCreatedBy(userId);
        return documentRepository.save(d);
    }

    static String fileName(String number, int versionNo) {
        return number + "-V" + versionNo + ".pdf";
    }

    byte[] render(Long companyId, QuotationSnapshotBuilder.Snapshot s, boolean draft) {
        return renderer.render("quotation", model(companyId, s, draft));
    }

    Map<String, Object> model(Long companyId, QuotationSnapshotBuilder.Snapshot s, boolean draft) {
        var v = s.version();
        Map<String, Object> c = s.company();
        Map<String, Object> t = s.template();
        Set<Long> fileIds = new HashSet<>();
        for (String key : List.of("logoFileId", "signatureFileId", "sealFileId")) {
            if (c.get(key) instanceof Number n) {
                fileIds.add(n.longValue());
            }
        }
        boolean showImages = Boolean.TRUE.equals(t.get("showImages"));
        if (showImages) {
            v.items().stream().map(QuotationDtos.ItemResponse::imageFileId).filter(Objects::nonNull).forEach(fileIds::add);
        }
        Map<Long, String> images = images(companyId, fileIds);
        String code = String.valueOf(t.get("code"));

        Map<String, Object> m = new HashMap<>();
        m.put("s", s);
        m.put("v", v);
        m.put("c", c);
        m.put("t", t);
        m.put("fmt", new PdfFormat(v.currency()));
        m.put("draft", draft);
        m.put("technical", QuotationTemplate.DETAILED.equals(code));
        m.put("export", QuotationTemplate.EXPORT.equals(code));
        m.put("accent", t.get("accentColor") == null ? "#1f4e79" : t.get("accentColor"));
        m.put("showImages", showImages);
        m.put("showSpecs", Boolean.TRUE.equals(t.get("showSpecs")));
        m.put("showBank", Boolean.TRUE.equals(t.get("showBank")));
        m.put("showHsn", Boolean.TRUE.equals(t.get("showHsn")));
        m.put("intra", v.taxTreatment() == PricingEngine.TaxTreatment.INTRA_STATE);
        m.put("taxed", v.totals().totalTax() != null && v.totals().totalTax().signum() > 0);
        m.put("supplyLabel", SUPPLY_LABELS.getOrDefault(v.supplyType(), String.valueOf(v.supplyType())));
        m.put("treatmentLabel", TREATMENT_LABELS.getOrDefault(v.taxTreatment(), String.valueOf(v.taxTreatment())));
        m.put("logo", imageOf(c.get("logoFileId"), images));
        m.put("signature", imageOf(c.get("signatureFileId"), images));
        m.put("seal", imageOf(c.get("sealFileId"), images));
        m.put("itemImages", images);
        m.put("hasDiscount", v.items().stream().anyMatch(i -> i.itemDiscountAmount() != null && i.itemDiscountAmount().signum() > 0));
        m.put("technicalItems", v.items().stream().filter(i -> i.itemType() == PricingEngine.LineKind.MACHINE).toList());
        return m;
    }

    private static String imageOf(Object id, Map<Long, String> images) {
        return id instanceof Number n ? images.get(n.longValue()) : null;
    }

    private Map<Long, String> images(Long companyId, Set<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> out = new HashMap<>();
        for (StoredFile f : fileRepository.findByCompanyIdAndIdIn(companyId, ids)) {
            if (f.getContentType() == null || !f.getContentType().startsWith("image/")) {
                continue;
            }
            try {
                out.put(f.getId(), "data:" + f.getContentType() + ";base64,"
                        + Base64.getEncoder().encodeToString(fileService.readContent(f)));
            } catch (RuntimeException e) {
                // a missing image must not block the document; it is simply left out
                log.warn("Image {} unavailable for PDF: {}", f.getId(), e.getMessage());
            }
        }
        return out;
    }

    // ---- access --------------------------------------------------------------------------------

    /** The stored PDF of an issued version (current version when versionNo is null). */
    @Transactional
    public Pdf issuedPdf(Long quotationId, Integer versionNo) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.findVisible(quotationId);
        if (!access.canDownload(q, user)) {
            throw new AccessDeniedException("You cannot download this quotation");
        }
        QuotationVersion v = version(q, versionNo);
        if (!v.isLocked()) {
            throw BusinessException.conflict("Version " + v.getVersionNo() + " is a draft; use the preview instead");
        }
        QuotationDocument d = documentRepository.findFirstByVersionIdAndDocumentType(v.getId(), QuotationDocument.Type.ISSUED_PDF)
                // issued before PDF storage existed or storage was unavailable: generated once from the frozen snapshot
                .orElseGet(() -> store(q, v, user.userId()));
        byte[] content = read(d);
        auditService.record("QUOTATION", q.getId(), "PDF_DOWNLOADED", Map.of("versionNo", v.getVersionNo()));
        return new Pdf(content, fileName(q.getQuotationNumber(), v.getVersionNo()));
    }

    /** Preview of the current version: the stored PDF when issued, a watermarked render for drafts. */
    @Transactional
    public Pdf preview(Long quotationId) {
        Quotation q = quotationService.findVisible(quotationId);
        QuotationVersion v = quotationService.currentVersion(q);
        if (v.isLocked()) {
            return issuedPdf(quotationId, v.getVersionNo());
        }
        if (v.getItems().isEmpty()) {
            throw new BusinessException("Add at least one item to preview the quotation");
        }
        var template = templateService.byCode(q.getCompanyId(), v.getTemplateCode());
        String json = snapshotBuilder.build(q, v, quotationService.company(), template, null);
        byte[] pdf = render(q.getCompanyId(), snapshotBuilder.read(json), true);
        return new Pdf(pdf, q.getQuotationNumber() + "-V" + v.getVersionNo() + "-DRAFT.pdf");
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> documents(Long quotationId) {
        Quotation q = quotationService.findVisible(quotationId);
        List<QuotationDocument> docs = documentRepository.findByQuotationIdOrderByCreatedAtDesc(q.getId());
        Map<Long, Integer> versionNos = versionRepository.findAllById(docs.stream().map(QuotationDocument::getVersionId).toList())
                .stream().collect(Collectors.toMap(QuotationVersion::getId, QuotationVersion::getVersionNo));
        Instant now = Instant.now();
        return docs.stream().map(d -> new DocumentResponse(d.getId(), versionNos.getOrDefault(d.getVersionId(), 0),
                d.getTemplateCode(), d.getSha256(), d.getCreatedAt(),
                d.getShareTokenHash() != null && d.getShareExpiresAt() != null && d.getShareExpiresAt().isAfter(now),
                d.getShareExpiresAt())).toList();
    }

    /** Creates a time-limited public link to an issued PDF; a new link replaces (revokes) the previous one. */
    @Transactional
    public ShareResponse share(Long quotationId, ShareRequest r) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.findVisible(quotationId);
        if (!access.canDownload(q, user)) {
            throw new AccessDeniedException("You cannot share this quotation");
        }
        if (q.getStatus() == QuotationStatus.CANCELLED) {
            throw BusinessException.conflict("Cancelled quotations cannot be shared");
        }
        QuotationVersion v = version(q, r == null ? null : r.versionNo());
        if (!v.isLocked()) {
            throw BusinessException.conflict("Only issued versions can be shared");
        }
        int days = r == null || r.days() == null ? 7 : r.days();
        if (days < 1 || days > MAX_SHARE_DAYS) {
            throw BusinessException.field("days", "Choose between 1 and " + MAX_SHARE_DAYS + " days");
        }
        QuotationDocument d = documentRepository.findFirstByVersionIdAndDocumentType(v.getId(), QuotationDocument.Type.ISSUED_PDF)
                .orElseGet(() -> store(q, v, user.userId()));
        String token = Hashing.randomToken(32);
        d.setShareTokenHash(Hashing.sha256Hex(token));
        d.setShareExpiresAt(Instant.now().plus(Duration.ofDays(days)));
        documentRepository.save(d);
        auditService.record("QUOTATION", q.getId(), "SHARE_LINK_CREATED", Map.of("versionNo", v.getVersionNo(), "days", days));
        return new ShareResponse(publicBaseUrl + "/api/v1/public/quotation-documents/" + token, d.getShareExpiresAt(), v.getVersionNo());
    }

    @Transactional
    public void revokeShares(Long quotationId) {
        CurrentUser user = SecurityUtils.current();
        Quotation q = quotationService.findVisible(quotationId);
        if (!access.canDownload(q, user)) {
            throw new AccessDeniedException("You cannot manage sharing of this quotation");
        }
        documentRepository.findByQuotationIdOrderByCreatedAtDesc(q.getId()).forEach(d -> {
            d.setShareTokenHash(null);
            d.setShareExpiresAt(null);
        });
        auditService.record("QUOTATION", q.getId(), "SHARE_LINKS_REVOKED");
    }

    /** Public, unauthenticated access by share token. Opening a sent quotation marks it as viewed. */
    @Transactional
    public Pdf shared(String token) {
        if (token == null || token.length() < 20 || token.length() > 100) {
            throw new NotFoundException("Document", token);
        }
        QuotationDocument d = documentRepository.findByShareTokenHash(Hashing.sha256Hex(token))
                .filter(x -> x.getShareExpiresAt() != null && x.getShareExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "This link is invalid or has expired"));
        QuotationVersion v = versionRepository.findById(d.getVersionId()).orElseThrow();
        Quotation q = v.getQuotation();
        if (q.getStatus() == QuotationStatus.CANCELLED) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "This link is invalid or has expired");
        }
        byte[] content = read(d);
        workflowService.markViewedBySystem(q.getId());
        auditService.record(q.getCompanyId(), null, "QUOTATION", q.getId(), "SHARED_PDF_OPENED",
                Map.of("versionNo", v.getVersionNo()));
        return new Pdf(content, fileName(q.getQuotationNumber(), v.getVersionNo()));
    }

    private byte[] read(QuotationDocument d) {
        StoredFile f = fileRepository.findByIdAndCompanyId(d.getFileId(), d.getCompanyId()).orElseThrow();
        byte[] content = fileService.readContent(f);
        if (!Hashing.sha256Hex(content).equals(d.getSha256())) {
            log.error("Stored PDF {} failed its integrity check", d.getId());
            throw new BusinessException(HttpStatus.INTERNAL_SERVER_ERROR, "The stored document failed its integrity check");
        }
        return content;
    }

    private QuotationVersion version(Quotation q, Integer versionNo) {
        if (versionNo == null) {
            return quotationService.currentVersion(q);
        }
        return versionRepository.findByQuotationIdAndVersionNo(q.getId(), versionNo)
                .orElseThrow(() -> new NotFoundException("Version", versionNo));
    }
}
