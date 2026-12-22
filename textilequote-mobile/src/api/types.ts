export type QuotationStatus =
  | 'DRAFT' | 'PENDING_APPROVAL' | 'APPROVED' | 'ISSUED' | 'SENT' | 'VIEWED' | 'ACCEPTED' | 'REJECTED' | 'EXPIRED' | 'CANCELLED';

export interface Me {
  id: number;
  fullName: string;
  email: string;
  roleName: string;
  permissions: string[];
  company: { id: number; name: string };
}

export interface TokenResponse { accessToken: string; refreshToken: string; user: Me }

export interface CustomerSummary {
  id: number;
  customerCode: string;
  companyName: string;
  contactPerson?: string;
  mobile?: string;
  email?: string;
  gstin?: string;
  city?: string;
  state?: string;
  stateCode?: string;
  countryCode: string;
  status: 'ACTIVE' | 'INACTIVE';
}

export interface Address { id: number; addressType: string; label?: string; formatted: string; defaultAddress: boolean }
export interface Contact { id: number; name: string; designation?: string; mobile?: string; email?: string; primary: boolean }
export interface Customer extends CustomerSummary {
  addresses: Address[];
  contacts: Contact[];
  notes?: string;
}

export interface MachineSummary {
  id: number;
  machineCode: string;
  name: string;
  category: { id: number; name: string };
  brand?: string;
  modelNumber?: string;
  standardPrice: string;
  currency: string;
  pricingType: string;
  gstRate: string;
  status: 'ACTIVE' | 'INACTIVE';
  primaryImageUrl?: string;
}

export interface Machine extends MachineSummary {
  description?: string;
  hsnCode?: string;
  unit: string;
  specifications: { fieldId: number; label: string; displayValue: string; active: boolean }[];
  images: { id: number; primary: boolean; url?: string; caption?: string }[];
  version: number;
}

export interface QuotationSummary {
  id: number;
  quotationNumber: string;
  status: QuotationStatus;
  customerName: string;
  createdBy: { id: number; name: string };
  currentVersionNo: number;
  quotationDate: string;
  validUntil?: string;
  currency: string;
  grandTotal: string;
}

export interface QuotationItem {
  lineNo: number;
  itemType: 'MACHINE' | 'ACCESSORY' | 'CHARGE';
  machineId?: number;
  accessoryId?: number;
  chargeType?: string;
  name: string;
  hsnCode?: string;
  unit?: string;
  quantity: string;
  unitPrice: string;
  discountType: 'NONE' | 'PERCENT' | 'FIXED';
  discountValue?: string;
  gstRate: string;
  taxableAmount: string;
  cgstAmount: string;
  sgstAmount: string;
  igstAmount: string;
  totalAmount: string;
}

export interface QuotationTotals {
  subTotal: string;
  totalDiscount: string;
  taxableAmount: string;
  cgstTotal: string;
  sgstTotal: string;
  igstTotal: string;
  totalTax: string;
  roundOff: string;
  grandTotal: string;
  amountInWords: string;
}

export interface QuotationVersion {
  versionNo: number;
  locked: boolean;
  quotationDate: string;
  validUntil?: string;
  currency: string;
  customerId: number;
  customerName: string;
  supplyType: string;
  taxTreatment: string;
  paymentTerms?: string;
  deliveryTerms?: string;
  warrantyTerms?: string;
  installationTerms?: string;
  otherConditions?: string;
  items: QuotationItem[];
  totals: QuotationTotals;
  version: number;
}

export interface QuotationActions {
  canEdit: boolean;
  canSubmit: boolean;
  canIssue: boolean;
  canApprove: boolean;
  canRevise: boolean;
  canCancel: boolean;
  canMarkSent: boolean;
  canRecordOutcome: boolean;
  canDownload: boolean;
}

export interface Quotation {
  id: number;
  quotationNumber: string;
  status: QuotationStatus;
  customer: { id: number; name: string };
  createdBy: { id: number; name: string };
  currentVersionNo: number;
  currency: string;
  grandTotal: string;
  version: number;
  current: QuotationVersion;
  actions: QuotationActions;
}

export interface ItemRequest {
  itemType: 'MACHINE' | 'ACCESSORY' | 'CHARGE';
  machineId?: number;
  accessoryId?: number;
  chargeType?: string;
  name?: string;
  quantity: string;
  unitPrice?: string;
  discountType?: 'NONE' | 'PERCENT' | 'FIXED';
  discountValue?: string;
  gstRate?: string;
}

export interface QuotationDefaults {
  quotationDate: string;
  validUntil: string;
  currency: string;
  paymentTerms?: string;
  deliveryTerms?: string;
  warrantyTerms?: string;
  installationTerms?: string;
  otherConditions?: string;
}

export interface Approval {
  id: number;
  quotationId: number;
  quotationNumber: string;
  customerName: string;
  currency: string;
  grandTotal: string;
  versionNo: number;
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN';
  submittedBy: { id: number; name: string };
  submitComment?: string;
  submittedAt: string;
  canDecide: boolean;
}

export interface DashboardData {
  primaryCurrency: string;
  companyWide: boolean;
  kpis: {
    created: number;
    quoted: number;
    accepted: number;
    winRatePercent: string | null;
    quotedValue: { currency: string; amount: string }[];
    acceptedValue: { currency: string; amount: string }[];
    openPipeline: { currency: string; amount: string }[];
    pendingApprovals: number;
  };
  expiringSoon: QuotationSummaryLine[];
  recent: QuotationSummaryLine[];
}

export interface QuotationSummaryLine {
  id: number;
  quotationNumber: string;
  customerName: string;
  status: QuotationStatus;
  currency: string;
  grandTotal: string;
  validUntil?: string;
}
