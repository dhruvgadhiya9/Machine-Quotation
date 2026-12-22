package com.textilequote.company;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class CompanyDtos {

    public static final String GSTIN_RULE = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$";
    public static final String PAN_RULE = "^$|^[A-Z]{5}[0-9]{4}[A-Z]$";
    public static final String IFSC_RULE = "^$|^[A-Z]{4}0[A-Z0-9]{6}$";
    public static final String STATE_CODE_RULE = "^$|^[0-9]{2}$";

    private CompanyDtos() {
    }

    public record CompanyResponse(Long id, String name, String registeredAddress, String officeAddress, String gstin,
                                  String pan, String email, String mobile, String website, String city,
                                  String pincode, String state, String stateCode, String country, String countryCode,
                                  String defaultCurrency, String bankName, String accountHolder, String accountNumber,
                                  String ifsc, String bankBranch, String upiId, String authorizedSignatory,
                                  String signatoryDesignation, Long logoFileId, String logoUrl, Long signatureFileId,
                                  String signatureUrl, Long sealFileId, String sealUrl, long version) {
    }

    public record UpdateCompanyRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 2000) String registeredAddress,
            @Size(max = 2000) String officeAddress,
            @Pattern(regexp = GSTIN_RULE, message = "Invalid GSTIN") String gstin,
            @Pattern(regexp = PAN_RULE, message = "Invalid PAN") String pan,
            @Email @Size(max = 190) String email,
            @Size(max = 20) String mobile,
            @Size(max = 255) String website,
            @Size(max = 100) String city,
            @Size(max = 12) String pincode,
            @Size(max = 100) String state,
            @Pattern(regexp = STATE_CODE_RULE, message = "State code must be 2 digits") String stateCode,
            @NotBlank @Size(max = 100) String country,
            @NotBlank @Pattern(regexp = "^[A-Z]{2}$", message = "ISO country code") String countryCode,
            @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "ISO currency code") String defaultCurrency,
            @Size(max = 150) String bankName,
            @Size(max = 150) String accountHolder,
            @Size(max = 40) String accountNumber,
            @Pattern(regexp = IFSC_RULE, message = "Invalid IFSC") String ifsc,
            @Size(max = 150) String bankBranch,
            @Size(max = 100) String upiId,
            @Size(max = 150) String authorizedSignatory,
            @Size(max = 100) String signatoryDesignation,
            Long version) {
    }

    public record SettingsResponse(String quotationPrefix, int quotationStartSequence, int quotationSequenceDigits,
                                   int defaultValidityDays, boolean approvalRequired, boolean roundOffEnabled,
                                   String defaultTemplateCode, String defaultPaymentTerms,
                                   String defaultDeliveryTerms, String defaultWarrantyTerms,
                                   String defaultInstallationTerms, String defaultOtherConditions, long version) {
        public static SettingsResponse of(CompanySettings s) {
            return new SettingsResponse(s.getQuotationPrefix(), s.getQuotationStartSequence(),
                    s.getQuotationSequenceDigits(), s.getDefaultValidityDays(), s.isApprovalRequired(),
                    s.isRoundOffEnabled(), s.getDefaultTemplateCode(), s.getDefaultPaymentTerms(),
                    s.getDefaultDeliveryTerms(), s.getDefaultWarrantyTerms(), s.getDefaultInstallationTerms(),
                    s.getDefaultOtherConditions(), s.getVersion());
        }
    }

    public record UpdateSettingsRequest(
            @NotBlank @Pattern(regexp = "^[A-Z0-9]{1,10}$", message = "1-10 uppercase letters or digits")
            String quotationPrefix,
            @Min(1) @Max(99_999_999) int quotationStartSequence,
            @Min(3) @Max(8) int quotationSequenceDigits,
            @Min(1) @Max(365) int defaultValidityDays,
            boolean approvalRequired,
            boolean roundOffEnabled,
            @NotBlank @Pattern(regexp = "STANDARD_QUOTATION|DETAILED_TECHNICAL_QUOTATION|EXPORT_QUOTATION")
            String defaultTemplateCode,
            @Size(max = 4000) String defaultPaymentTerms,
            @Size(max = 4000) String defaultDeliveryTerms,
            @Size(max = 4000) String defaultWarrantyTerms,
            @Size(max = 4000) String defaultInstallationTerms,
            @Size(max = 4000) String defaultOtherConditions,
            Long version) {
    }
}
