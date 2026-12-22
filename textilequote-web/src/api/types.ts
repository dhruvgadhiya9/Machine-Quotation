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
