export type RecordStatus = 'ACTIVE' | 'INACTIVE'

export interface Me {
  id: number
  fullName: string
  email: string
  mobile?: string
  designation?: string
  roleCode: string
  roleName: string
  permissions: string[]
  company: { id: number; name: string }
}

export interface TokenResponse {
  accessToken: string
  refreshToken: string
  expiresInSeconds: number
  user: Me
}

export interface SessionInfo {
  id: number
  deviceInfo?: string
  ipAddress?: string
  createdAt: string
  lastUsedAt?: string
  expiresAt: string
  current: boolean
}

export interface Employee {
  id: number
  fullName: string
  email: string
  mobile?: string
  designation?: string
  roleId: number
  roleCode: string
  roleName: string
  status: RecordStatus
  lastLoginAt?: string
  createdAt: string
}

export interface UserSummary {
  id: number
  fullName: string
  email: string
}

export interface PermissionInfo {
  code: string
  module: string
  description: string
}

export interface Role {
  id: number
  code: string
  name: string
  description?: string
  systemRole: boolean
  permissions: string[]
}

export interface CompanyProfile {
  id: number
  name: string
  registeredAddress?: string
  officeAddress?: string
  gstin?: string
  pan?: string
  email?: string
  mobile?: string
  website?: string
  city?: string
  pincode?: string
  state?: string
  stateCode?: string
  country: string
  countryCode: string
  defaultCurrency: string
  bankName?: string
  accountHolder?: string
  accountNumber?: string
  ifsc?: string
  bankBranch?: string
  upiId?: string
  authorizedSignatory?: string
  signatoryDesignation?: string
  logoFileId?: number
  logoUrl?: string
  signatureFileId?: number
  signatureUrl?: string
  sealFileId?: number
  sealUrl?: string
  version: number
}

export type TemplateCode = 'STANDARD_QUOTATION' | 'DETAILED_TECHNICAL_QUOTATION' | 'EXPORT_QUOTATION'

export interface CompanySettings {
  quotationPrefix: string
  quotationStartSequence: number
  quotationSequenceDigits: number
  defaultValidityDays: number
  approvalRequired: boolean
  roundOffEnabled: boolean
  defaultTemplateCode: TemplateCode
  defaultPaymentTerms?: string
  defaultDeliveryTerms?: string
  defaultWarrantyTerms?: string
  defaultInstallationTerms?: string
  defaultOtherConditions?: string
  version: number
}

export interface AuditLogEntry {
  id: number
  userId?: number
  entityType: string
  entityId?: number
  action: string
  details?: string
  ipAddress?: string
  createdAt: string
}

export interface StoredFileInfo {
  id: number
  originalName: string
  contentType: string
  sizeBytes: number
  sha256: string
  category: string
  createdAt: string
  url: string
  urlExpiresAt: string
}

export type CustomerType = 'MANUFACTURER' | 'TRADER' | 'DEALER' | 'EXPORTER' | 'INSTITUTION' | 'INDIVIDUAL' | 'OTHER'
export const CUSTOMER_TYPES: CustomerType[] = ['MANUFACTURER', 'TRADER', 'DEALER', 'EXPORTER', 'INSTITUTION', 'INDIVIDUAL', 'OTHER']
export type AddressType = 'BILLING' | 'SHIPPING'

export interface CustomerContact {
  id: number
  name: string
  designation?: string
  mobile?: string
  email?: string
  primary: boolean
}

export interface CustomerAddress {
  id: number
  addressType: AddressType
  label?: string
  line1: string
  line2?: string
  city?: string
  state?: string
  stateCode?: string
  country: string
  countryCode: string
  pincode?: string
  defaultAddress: boolean
  formatted: string
}

export interface CustomerSummary {
  id: number
  customerCode: string
  customerType: CustomerType
  companyName: string
  contactPerson?: string
  mobile?: string
  email?: string
  gstin?: string
  city?: string
  state?: string
  stateCode?: string
  countryCode: string
  status: RecordStatus
  createdAt: string
}

export interface Customer extends CustomerSummary {
  alternateMobile?: string
  pan?: string
  country: string
  pincode?: string
  notes?: string
  contacts: CustomerContact[]
  addresses: CustomerAddress[]
  updatedAt: string
  version: number
}

// --- Machine catalogue (Phase 4) ---------------------------------------------------------------

export type GstClassification = 'TAXABLE' | 'EXEMPT' | 'NIL_RATED' | 'NON_GST' | 'ZERO_RATED'
export const GST_CLASSIFICATIONS: { value: GstClassification; label: string }[] = [
  { value: 'TAXABLE', label: 'Taxable' },
  { value: 'EXEMPT', label: 'Exempt' },
  { value: 'NIL_RATED', label: 'Nil rated' },
  { value: 'NON_GST', label: 'Non-GST' },
  { value: 'ZERO_RATED', label: 'Zero rated (export)' },
]
export type PricingType = 'TAX_EXCLUSIVE' | 'TAX_INCLUSIVE'

export interface TaxRate {
  id: number
  name: string
  rate: string
  classification: GstClassification
  description?: string
  active: boolean
}

export interface MachineCategory {
  id: number
  code: string
  name: string
  description?: string
  displayOrder: number
  status: RecordStatus
  version: number
}

export type SpecFieldType = 'TEXT' | 'NUMBER' | 'DECIMAL' | 'DROPDOWN' | 'BOOLEAN' | 'TEXTAREA'
export const SPEC_FIELD_TYPES: { value: SpecFieldType; label: string }[] = [
  { value: 'TEXT', label: 'Text' },
  { value: 'NUMBER', label: 'Whole number' },
  { value: 'DECIMAL', label: 'Decimal number' },
  { value: 'DROPDOWN', label: 'Dropdown' },
  { value: 'BOOLEAN', label: 'Yes / No' },
  { value: 'TEXTAREA', label: 'Long text' },
]

export interface SpecificationField {
  id: number
  categoryId: number
  fieldKey: string
  label: string
  fieldType: SpecFieldType
  unit?: string
  required: boolean
  defaultValue?: string
  options: string[]
  displayOrder: number
  showInPdf: boolean
  active: boolean
}

export interface SpecValue {
  fieldId: number
  fieldKey: string
  label: string
  fieldType: SpecFieldType
  unit?: string
  value: string
  displayValue: string
  showInPdf: boolean
  displayOrder: number
  active: boolean
}

export interface MachineImage {
  id: number
  fileId: number
  caption?: string
  primary: boolean
  displayOrder: number
  url?: string
}

export type MachineDocumentType = 'BROCHURE' | 'SPECIFICATION_SHEET' | 'MANUAL' | 'OTHER'
export interface MachineDocument {
  id: number
  fileId: number
  documentType: MachineDocumentType
  title: string
  originalName?: string
  sizeBytes: number
  url?: string
}

export interface MachineSummary {
  id: number
  machineCode: string
  name: string
  category: { id: number; name: string }
  brand?: string
  modelNumber?: string
  standardPrice: string
  currency: string
  pricingType: PricingType
  gstRate: string
  status: RecordStatus
  primaryImageUrl?: string
  updatedAt: string
}

export interface Machine extends Omit<MachineSummary, 'primaryImageUrl'> {
  manufacturer?: string
  description?: string
  hsnCode?: string
  gstClassification: GstClassification
  unit: string
  warrantyPeriod?: number
  warrantyUnit?: 'MONTHS' | 'YEARS'
  defaultPaymentTerms?: string
  defaultDeliveryTerms?: string
  specifications: SpecValue[]
  images: MachineImage[]
  documents: MachineDocument[]
  accessories: { id: number; accessoryCode: string; name: string; standardPrice: string; status: RecordStatus }[]
  createdAt: string
  version: number
}

export interface Accessory {
  id: number
  accessoryCode: string
  name: string
  description?: string
  imageFileId?: number
  imageUrl?: string
  standardPrice: string
  currency: string
  pricingType: PricingType
  unit: string
  hsnCode?: string
  gstClassification: GstClassification
  gstRate: string
  status: RecordStatus
  updatedAt: string
  version: number
}
