package com.textilequote.customer;

import com.textilequote.common.entity.RecordStatus;
import com.textilequote.company.CompanyDtos;
import com.textilequote.user.UserDtos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record ContactRequest(
            @NotBlank @Size(max = 150) String name,
            @Size(max = 100) String designation,
            @Pattern(regexp = UserDtos.MOBILE_RULE, message = "Invalid mobile number") String mobile,
            @Email @Size(max = 190) String email,
            boolean primary) {
    }

    public record AddressRequest(
            @NotNull CustomerAddress.Type addressType,
            @Size(max = 100) String label,
            @NotBlank @Size(max = 255) String line1,
            @Size(max = 255) String line2,
            @Size(max = 100) String city,
            @Size(max = 100) String state,
            @Pattern(regexp = CompanyDtos.STATE_CODE_RULE, message = "State code must be 2 digits") String stateCode,
            @Size(max = 100) String country,
            @Pattern(regexp = "^$|^[A-Z]{2}$", message = "ISO country code") String countryCode,
            @Size(max = 12) String pincode,
            boolean defaultAddress) {
    }

    public record CustomerRequest(
            @Size(max = 30) @Pattern(regexp = "^$|^[A-Za-z0-9/_-]+$", message = "Letters, digits, / _ - only")
            String customerCode,
            @NotNull Customer.Type customerType,
            @NotBlank @Size(max = 200) String companyName,
            @Size(max = 150) String contactPerson,
            @Pattern(regexp = UserDtos.MOBILE_RULE, message = "Invalid mobile number") String mobile,
            @Pattern(regexp = UserDtos.MOBILE_RULE, message = "Invalid mobile number") String alternateMobile,
            @Email @Size(max = 190) String email,
            @Pattern(regexp = CompanyDtos.GSTIN_RULE, message = "Invalid GSTIN") String gstin,
            @Pattern(regexp = CompanyDtos.PAN_RULE, message = "Invalid PAN") String pan,
            @Size(max = 100) String country,
            @Pattern(regexp = "^$|^[A-Z]{2}$", message = "ISO country code") String countryCode,
            @Size(max = 100) String state,
            @Pattern(regexp = CompanyDtos.STATE_CODE_RULE, message = "State code must be 2 digits") String stateCode,
            @Size(max = 100) String city,
            @Size(max = 12) String pincode,
            @Size(max = 4000) String notes,
            /* Set to true after the user confirmed a possible duplicate (same mobile or name). */
            boolean confirmDuplicate,
            /* Optional on create: initial contacts and addresses. Ignored on update. */
            List<@Valid ContactRequest> contacts,
            List<@Valid AddressRequest> addresses,
            Long version) {
    }

    public record ContactResponse(Long id, String name, String designation, String mobile, String email,
                                  boolean primary) {
        public static ContactResponse of(CustomerContact c) {
            return new ContactResponse(c.getId(), c.getName(), c.getDesignation(), c.getMobile(), c.getEmail(),
                    c.isPrimary());
        }
    }

    public record AddressResponse(Long id, CustomerAddress.Type addressType, String label, String line1, String line2,
                                  String city, String state, String stateCode, String country, String countryCode,
                                  String pincode, boolean defaultAddress, String formatted) {
        public static AddressResponse of(CustomerAddress a) {
            return new AddressResponse(a.getId(), a.getAddressType(), a.getLabel(), a.getLine1(), a.getLine2(),
                    a.getCity(), a.getState(), a.getStateCode(), a.getCountry(), a.getCountryCode(), a.getPincode(),
                    a.isDefaultAddress(), a.formatted());
        }
    }

    public record CustomerSummary(Long id, String customerCode, Customer.Type customerType, String companyName,
                                  String contactPerson, String mobile, String email, String gstin, String city,
                                  String state, String stateCode, String countryCode, RecordStatus status,
                                  Instant createdAt) {
        public static CustomerSummary of(Customer c) {
            return new CustomerSummary(c.getId(), c.getCustomerCode(), c.getCustomerType(), c.getCompanyName(),
                    c.getContactPerson(), c.getMobile(), c.getEmail(), c.getGstin(), c.getCity(), c.getState(),
                    c.getStateCode(), c.getCountryCode(), c.getStatus(), c.getCreatedAt());
        }
    }

    public record CustomerResponse(Long id, String customerCode, Customer.Type customerType, String companyName,
                                   String contactPerson, String mobile, String alternateMobile, String email,
                                   String gstin, String pan, String country, String countryCode, String state,
                                   String stateCode, String city, String pincode, String notes, RecordStatus status,
                                   List<ContactResponse> contacts, List<AddressResponse> addresses,
                                   Instant createdAt, Instant updatedAt, long version) {
        public static CustomerResponse of(Customer c) {
            return new CustomerResponse(c.getId(), c.getCustomerCode(), c.getCustomerType(), c.getCompanyName(),
                    c.getContactPerson(), c.getMobile(), c.getAlternateMobile(), c.getEmail(), c.getGstin(),
                    c.getPan(), c.getCountry(), c.getCountryCode(), c.getState(), c.getStateCode(), c.getCity(),
                    c.getPincode(), c.getNotes(), c.getStatus(),
                    c.getContacts().stream().map(ContactResponse::of).toList(),
                    c.getAddresses().stream().map(AddressResponse::of).toList(),
                    c.getCreatedAt(), c.getUpdatedAt(), c.getVersion());
        }
    }

    public record DuplicateMatch(Long id, String customerCode, String companyName, String mobile, String gstin,
                                 String reason) {
    }
}
