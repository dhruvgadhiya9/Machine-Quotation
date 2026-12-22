package com.textilequote.customer;

import com.textilequote.audit.AuditService;
import com.textilequote.common.api.PageRequests;
import com.textilequote.common.api.PageResponse;
import com.textilequote.common.entity.RecordStatus;
import com.textilequote.common.exception.BusinessException;
import com.textilequote.common.exception.NotFoundException;
import com.textilequote.common.security.CurrentUser;
import com.textilequote.common.security.SecurityUtils;
import com.textilequote.common.sequence.DocumentSequenceService;
import com.textilequote.company.CompanyService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class CustomerService {

    private static final Set<String> SORTABLE = Set.of("companyName", "customerCode", "createdAt", "city", "updatedAt");

    private final CustomerRepository repository;
    private final DocumentSequenceService sequenceService;
    private final AuditService auditService;

    public CustomerService(CustomerRepository repository, DocumentSequenceService sequenceService,
                           AuditService auditService) {
        this.repository = repository;
        this.sequenceService = sequenceService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerDtos.CustomerSummary> search(String q, RecordStatus status, Customer.Type type,
                                                             String stateCode, String city, int page, int size,
                                                             String sort) {
        var pageable = PageRequests.of(page, size, sort, SORTABLE, "updatedAt");
        return PageResponse.of(repository.search(SecurityUtils.companyId(), blank(q), status, type, blank(stateCode),
                blank(city), pageable), CustomerDtos.CustomerSummary::of);
    }

    /** Tenant-scoped lookup; another company's id is reported as not found. */
    @Transactional(readOnly = true)
    public Customer find(Long id) {
        return repository.findByIdAndCompanyId(id, SecurityUtils.companyId())
                .orElseThrow(() -> new NotFoundException("Customer", id));
    }

    @Transactional(readOnly = true)
    public CustomerDtos.CustomerResponse get(Long id) {
        return CustomerDtos.CustomerResponse.of(find(id));
    }

    @Transactional(readOnly = true)
    public List<CustomerDtos.DuplicateMatch> possibleDuplicates(Long excludeId, String gstin, String mobile,
                                                                String name) {
        String g = upper(gstin);
        String m = blank(mobile);
        String n = blank(name);
        if (g == null && m == null && n == null) {
            return List.of();
        }
        return repository.findPossibleDuplicates(SecurityUtils.companyId(), excludeId, g, m, n).stream()
                .map(c -> new CustomerDtos.DuplicateMatch(c.getId(), c.getCustomerCode(), c.getCompanyName(),
                        c.getMobile(), c.getGstin(), reason(c, g, m)))
                .toList();
    }

    @Transactional
    public CustomerDtos.CustomerResponse create(CustomerDtos.CustomerRequest r) {
        CurrentUser user = SecurityUtils.current();
        checkDuplicates(null, r);
        Customer c = new Customer();
        c.setCompanyId(user.companyId());
        c.setCreatedBy(user.userId());
        String code = blank(r.customerCode());
        if (code == null) {
            code = "CUST-%05d".formatted(sequenceService.next(user.companyId(), "CUSTOMER", 0, 1));
        } else if (repository.existsByCompanyIdAndCustomerCodeIgnoreCase(user.companyId(), code)) {
            throw BusinessException.field("customerCode", "Customer code is already used");
        }
        c.setCustomerCode(code.toUpperCase(Locale.ROOT));
        apply(c, r);
        if (r.contacts() != null) {
            r.contacts().forEach(cr -> c.getContacts().add(newContact(c, cr)));
        }
        if (r.addresses() != null) {
            r.addresses().forEach(ar -> c.getAddresses().add(newAddress(c, ar)));
        }
        normalizePrimaryContact(c, null);
        normalizeDefaults(c, null);
        repository.save(c);
        auditService.record("CUSTOMER", c.getId(), "CREATED", Map.of("code", c.getCustomerCode()));
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse update(Long id, CustomerDtos.CustomerRequest r) {
        Customer c = find(id);
        CompanyService.checkVersion(r.version(), c.getVersion(), Customer.class);
        checkDuplicates(id, r);
        String code = blank(r.customerCode());
        if (code != null && !code.equalsIgnoreCase(c.getCustomerCode())) {
            if (repository.existsByCompanyIdAndCustomerCodeIgnoreCase(c.getCompanyId(), code)) {
                throw BusinessException.field("customerCode", "Customer code is already used");
            }
            c.setCustomerCode(code.toUpperCase(Locale.ROOT));
        }
        apply(c, r);
        repository.saveAndFlush(c);
        auditService.record("CUSTOMER", c.getId(), "UPDATED");
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse setStatus(Long id, RecordStatus status) {
        Customer c = find(id);
        c.setStatus(status);
        auditService.record("CUSTOMER", c.getId(), status == RecordStatus.ACTIVE ? "ACTIVATED" : "DEACTIVATED");
        return CustomerDtos.CustomerResponse.of(c);
    }

    // --- contacts -------------------------------------------------------------------------------

    @Transactional
    public CustomerDtos.CustomerResponse addContact(Long customerId, CustomerDtos.ContactRequest r) {
        Customer c = find(customerId);
        CustomerContact contact = newContact(c, r);
        c.getContacts().add(contact);
        normalizePrimaryContact(c, r.primary() ? contact : null);
        repository.flush();
        auditService.record("CUSTOMER", c.getId(), "CONTACT_ADDED", Map.of("name", r.name()));
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse updateContact(Long customerId, Long contactId, CustomerDtos.ContactRequest r) {
        Customer c = find(customerId);
        CustomerContact contact = c.getContacts().stream().filter(x -> x.getId().equals(contactId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Contact", contactId));
        contact.setName(r.name().trim());
        contact.setDesignation(blank(r.designation()));
        contact.setMobile(blank(r.mobile()));
        contact.setEmail(blank(r.email()));
        contact.setPrimary(r.primary());
        normalizePrimaryContact(c, r.primary() ? contact : null);
        auditService.record("CUSTOMER", c.getId(), "CONTACT_UPDATED", Map.of("contactId", contactId));
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse removeContact(Long customerId, Long contactId) {
        Customer c = find(customerId);
        if (!c.getContacts().removeIf(x -> x.getId().equals(contactId))) {
            throw new NotFoundException("Contact", contactId);
        }
        normalizePrimaryContact(c, null);
        auditService.record("CUSTOMER", c.getId(), "CONTACT_REMOVED", Map.of("contactId", contactId));
        return CustomerDtos.CustomerResponse.of(c);
    }

    // --- addresses ------------------------------------------------------------------------------

    @Transactional
    public CustomerDtos.CustomerResponse addAddress(Long customerId, CustomerDtos.AddressRequest r) {
        Customer c = find(customerId);
        CustomerAddress address = newAddress(c, r);
        c.getAddresses().add(address);
        normalizeDefaults(c, r.defaultAddress() ? address : null);
        repository.flush();
        auditService.record("CUSTOMER", c.getId(), "ADDRESS_ADDED", Map.of("type", r.addressType()));
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse updateAddress(Long customerId, Long addressId, CustomerDtos.AddressRequest r) {
        Customer c = find(customerId);
        CustomerAddress a = findAddress(c, addressId);
        fillAddress(a, r);
        normalizeDefaults(c, r.defaultAddress() ? a : null);
        auditService.record("CUSTOMER", c.getId(), "ADDRESS_UPDATED", Map.of("addressId", addressId));
        return CustomerDtos.CustomerResponse.of(c);
    }

    @Transactional
    public CustomerDtos.CustomerResponse removeAddress(Long customerId, Long addressId) {
        Customer c = find(customerId);
        if (!c.getAddresses().removeIf(x -> x.getId().equals(addressId))) {
            throw new NotFoundException("Address", addressId);
        }
        normalizeDefaults(c, null);
        auditService.record("CUSTOMER", c.getId(), "ADDRESS_REMOVED", Map.of("addressId", addressId));
        return CustomerDtos.CustomerResponse.of(c);
    }

    public CustomerAddress findAddress(Customer c, Long addressId) {
        return c.getAddresses().stream().filter(x -> x.getId().equals(addressId)).findFirst()
                .orElseThrow(() -> new NotFoundException("Address", addressId));
    }

    // --- helpers --------------------------------------------------------------------------------

    private void checkDuplicates(Long excludeId, CustomerDtos.CustomerRequest r) {
        String gstin = upper(r.gstin());
        List<Customer> matches = repository.findPossibleDuplicates(SecurityUtils.companyId(), excludeId, gstin,
                blank(r.mobile()), blank(r.companyName()));
        if (gstin != null && matches.stream().anyMatch(m -> gstin.equalsIgnoreCase(m.getGstin()))) {
            throw new BusinessException(HttpStatus.CONFLICT, "A customer with this GSTIN already exists", "gstin");
        }
        if (!matches.isEmpty() && !r.confirmDuplicate()) {
            Customer m = matches.getFirst();
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Possible duplicate of %s (%s). Confirm to save anyway.".formatted(m.getCompanyName(),
                            m.getCustomerCode()), "confirmDuplicate");
        }
    }

    private static String reason(Customer c, String gstin, String mobile) {
        if (gstin != null && gstin.equalsIgnoreCase(c.getGstin())) {
            return "Same GSTIN";
        }
        if (mobile != null && (mobile.equals(c.getMobile()) || mobile.equals(c.getAlternateMobile()))) {
            return "Same mobile number";
        }
        return "Same company name";
    }

    private void apply(Customer c, CustomerDtos.CustomerRequest r) {
        c.setCustomerType(r.customerType());
        c.setCompanyName(r.companyName().trim());
        c.setContactPerson(blank(r.contactPerson()));
        c.setMobile(blank(r.mobile()));
        c.setAlternateMobile(blank(r.alternateMobile()));
        c.setEmail(blank(r.email()));
        c.setGstin(upper(r.gstin()));
        c.setPan(upper(r.pan()) != null ? upper(r.pan())
                : (c.getGstin() != null ? c.getGstin().substring(2, 12) : null));
        c.setCountry(blank(r.country()) != null ? r.country().trim() : "India");
        c.setCountryCode(blank(r.countryCode()) != null ? r.countryCode() : "IN");
        c.setState(blank(r.state()));
        String stateCode = blank(r.stateCode());
        if (stateCode == null && c.getGstin() != null) {
            stateCode = c.getGstin().substring(0, 2);
        }
        c.setStateCode(stateCode);
        c.setCity(blank(r.city()));
        c.setPincode(blank(r.pincode()));
        c.setNotes(blank(r.notes()));
    }

    private CustomerContact newContact(Customer c, CustomerDtos.ContactRequest r) {
        CustomerContact contact = new CustomerContact();
        contact.setCompanyId(c.getCompanyId());
        contact.setCustomer(c);
        contact.setName(r.name().trim());
        contact.setDesignation(blank(r.designation()));
        contact.setMobile(blank(r.mobile()));
        contact.setEmail(blank(r.email()));
        contact.setPrimary(r.primary());
        return contact;
    }

    private CustomerAddress newAddress(Customer c, CustomerDtos.AddressRequest r) {
        CustomerAddress a = new CustomerAddress();
        a.setCompanyId(c.getCompanyId());
        a.setCustomer(c);
        fillAddress(a, r);
        return a;
    }

    private void fillAddress(CustomerAddress a, CustomerDtos.AddressRequest r) {
        a.setAddressType(r.addressType());
        a.setLabel(blank(r.label()));
        a.setLine1(r.line1().trim());
        a.setLine2(blank(r.line2()));
        a.setCity(blank(r.city()));
        a.setState(blank(r.state()));
        a.setStateCode(blank(r.stateCode()));
        a.setCountry(blank(r.country()) != null ? r.country().trim() : "India");
        a.setCountryCode(blank(r.countryCode()) != null ? r.countryCode() : "IN");
        a.setPincode(blank(r.pincode()));
        a.setDefaultAddress(r.defaultAddress());
    }

    /** Exactly one primary contact when contacts exist. */
    private static void normalizePrimaryContact(Customer c, CustomerContact preferred) {
        if (c.getContacts().isEmpty()) {
            return;
        }
        CustomerContact primary = preferred != null ? preferred
                : c.getContacts().stream().filter(CustomerContact::isPrimary).findFirst().orElse(c.getContacts().getFirst());
        c.getContacts().forEach(x -> x.setPrimary(x == primary));
    }

    /** Exactly one default address per address type when addresses of that type exist. */
    private static void normalizeDefaults(Customer c, CustomerAddress preferred) {
        for (CustomerAddress.Type type : CustomerAddress.Type.values()) {
            List<CustomerAddress> ofType = new ArrayList<>(c.getAddresses().stream()
                    .filter(a -> a.getAddressType() == type).toList());
            if (ofType.isEmpty()) {
                continue;
            }
            CustomerAddress def = preferred != null && preferred.getAddressType() == type ? preferred
                    : ofType.stream().filter(CustomerAddress::isDefaultAddress).findFirst().orElse(ofType.getFirst());
            ofType.forEach(a -> a.setDefaultAddress(a == def));
        }
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String upper(String s) {
        String b = blank(s);
        return b == null ? null : b.toUpperCase(Locale.ROOT);
    }
}
