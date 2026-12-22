package com.textilequote.company;

import com.textilequote.audit.AuditService;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.file.FileCategory;
import com.textilequote.file.FileService;
import com.textilequote.file.StoredFile;
import com.textilequote.file.StoredFileRepository;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Service
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanySettingsRepository settingsRepository;
    private final FileService fileService;
    private final StoredFileRepository fileRepository;
    private final AuditService auditService;

    public CompanyService(CompanyRepository companyRepository, CompanySettingsRepository settingsRepository,
                          FileService fileService, StoredFileRepository fileRepository, AuditService auditService) {
        this.companyRepository = companyRepository;
        this.settingsRepository = settingsRepository;
        this.fileService = fileService;
        this.fileRepository = fileRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Company current() {
        Long id = SecurityUtils.companyId();
        return companyRepository.findById(id).orElseThrow(() -> new NotFoundException("Company", id));
    }

    @Transactional(readOnly = true)
    public Company byId(Long companyId) {
        return companyRepository.findById(companyId).orElseThrow(() -> new NotFoundException("Company", companyId));
    }

    @Transactional(readOnly = true)
    public CompanySettings settings() {
        return settings(SecurityUtils.companyId());
    }

    @Transactional(readOnly = true)
    public CompanySettings settings(Long companyId) {
        return settingsRepository.findByCompanyId(companyId)
                .orElseThrow(() -> new NotFoundException("Company settings", companyId));
    }

    @Transactional(readOnly = true)
    public CompanyDtos.CompanyResponse profile() {
        return toResponse(current());
    }

    @Transactional
    public CompanyDtos.CompanyResponse update(CompanyDtos.UpdateCompanyRequest r) {
        Company c = current();
        checkVersion(r.version(), c.getVersion(), Company.class);
        c.setName(r.name().trim());
        c.setRegisteredAddress(r.registeredAddress());
        c.setOfficeAddress(r.officeAddress());
        c.setGstin(upper(r.gstin()));
        c.setPan(upper(r.pan()));
        c.setEmail(r.email());
        c.setMobile(r.mobile());
        c.setWebsite(r.website());
        c.setCity(r.city());
        c.setPincode(r.pincode());
        c.setState(r.state());
        c.setStateCode(r.stateCode());
        c.setCountry(r.country());
        c.setCountryCode(r.countryCode());
        c.setDefaultCurrency(r.defaultCurrency());
        c.setBankName(r.bankName());
        c.setAccountHolder(r.accountHolder());
        c.setAccountNumber(r.accountNumber());
        c.setIfsc(upper(r.ifsc()));
        c.setBankBranch(r.bankBranch());
        c.setUpiId(r.upiId());
        c.setAuthorizedSignatory(r.authorizedSignatory());
        c.setSignatoryDesignation(r.signatoryDesignation());
        companyRepository.saveAndFlush(c);
        auditService.record("COMPANY", c.getId(), "UPDATED");
        return toResponse(c);
    }

    public enum BrandingAsset { LOGO, SIGNATURE, SEAL }

    /** Uploads a new branding image. Older files are kept, so issued quotations keep their original branding. */
    @Transactional
    public CompanyDtos.CompanyResponse uploadBranding(BrandingAsset asset, MultipartFile upload) {
        Company c = current();
        FileCategory category = switch (asset) {
            case LOGO -> FileCategory.COMPANY_LOGO;
            case SIGNATURE -> FileCategory.SIGNATURE;
            case SEAL -> FileCategory.SEAL;
        };
        StoredFile file = fileService.upload(upload, category);
        switch (asset) {
            case LOGO -> c.setLogoFileId(file.getId());
            case SIGNATURE -> c.setSignatureFileId(file.getId());
            case SEAL -> c.setSealFileId(file.getId());
        }
        auditService.record("COMPANY", c.getId(), asset.name() + "_UPLOADED", Map.of("fileId", file.getId()));
        return toResponse(c);
    }

    @Transactional
    public CompanyDtos.CompanyResponse removeBranding(BrandingAsset asset) {
        Company c = current();
        switch (asset) {
            case LOGO -> c.setLogoFileId(null);
            case SIGNATURE -> c.setSignatureFileId(null);
            case SEAL -> c.setSealFileId(null);
        }
        auditService.record("COMPANY", c.getId(), asset.name() + "_REMOVED");
        return toResponse(c);
    }

    @Transactional
    public CompanyDtos.SettingsResponse updateSettings(CompanyDtos.UpdateSettingsRequest r) {
        CompanySettings s = settings();
        checkVersion(r.version(), s.getVersion(), CompanySettings.class);
        s.setQuotationPrefix(r.quotationPrefix());
        s.setQuotationStartSequence(r.quotationStartSequence());
        s.setQuotationSequenceDigits(r.quotationSequenceDigits());
        s.setDefaultValidityDays(r.defaultValidityDays());
        s.setApprovalRequired(r.approvalRequired());
        s.setRoundOffEnabled(r.roundOffEnabled());
        s.setDefaultTemplateCode(r.defaultTemplateCode());
        s.setDefaultPaymentTerms(r.defaultPaymentTerms());
        s.setDefaultDeliveryTerms(r.defaultDeliveryTerms());
        s.setDefaultWarrantyTerms(r.defaultWarrantyTerms());
        s.setDefaultInstallationTerms(r.defaultInstallationTerms());
        s.setDefaultOtherConditions(r.defaultOtherConditions());
        settingsRepository.saveAndFlush(s);
        auditService.record("COMPANY_SETTINGS", s.getId(), "UPDATED",
                Map.of("approvalRequired", r.approvalRequired(), "prefix", r.quotationPrefix()));
        return CompanyDtos.SettingsResponse.of(s);
    }

    CompanyDtos.CompanyResponse toResponse(Company c) {
        return new CompanyDtos.CompanyResponse(c.getId(), c.getName(), c.getRegisteredAddress(), c.getOfficeAddress(),
                c.getGstin(), c.getPan(), c.getEmail(), c.getMobile(), c.getWebsite(), c.getCity(), c.getPincode(),
                c.getState(), c.getStateCode(), c.getCountry(), c.getCountryCode(), c.getDefaultCurrency(),
                c.getBankName(), c.getAccountHolder(), c.getAccountNumber(), c.getIfsc(), c.getBankBranch(),
                c.getUpiId(), c.getAuthorizedSignatory(), c.getSignatoryDesignation(),
                c.getLogoFileId(), url(c.getLogoFileId()), c.getSignatureFileId(), url(c.getSignatureFileId()),
                c.getSealFileId(), url(c.getSealFileId()), c.getVersion());
    }

    private String url(Long fileId) {
        if (fileId == null) {
            return null;
        }
        return fileRepository.findByIdAndCompanyId(fileId, SecurityUtils.companyId())
                .map(fileService::urlOrNull).orElse(null);
    }

    /** Optimistic locking for edit forms: the client sends the version it loaded. */
    public static void checkVersion(Long requested, long actual, Class<?> type) {
        if (requested != null && requested != actual) {
            throw new ObjectOptimisticLockingFailureException(type, "stale");
        }
    }

    private static String upper(String s) {
        return s == null || s.isBlank() ? null : s.trim().toUpperCase();
    }
}
