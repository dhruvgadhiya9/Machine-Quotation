import type { QuotationStatus } from './types'

export interface Amount { currency: string; amount: string }
export interface StatusCount { status: QuotationStatus; count: number }
export interface TrendPoint { month: string; created: number; accepted: number; quotedValue: string; acceptedValue: string }
export interface QuotationLine {
  id: number; quotationNumber: string; quotationDate: string; validUntil?: string; customerName: string
  status: QuotationStatus; currency: string; grandTotal: string; createdByName?: string
}
export interface Dashboard {
  from: string; to: string; primaryCurrency: string; companyWide: boolean
  kpis: {
    created: number; quoted: number; accepted: number; rejected: number; expired: number; winRatePercent: string | null
    quotedValue: Amount[]; acceptedValue: Amount[]; openPipeline: Amount[]; pendingApprovals: number
  }
  byStatus: StatusCount[]; trend: TrendPoint[]; expiringSoon: QuotationLine[]; recent: QuotationLine[]
  topCustomers: { customerId: number; customerName: string; quotations: number; quotedValue: string }[]
  topMachines: { machineId: number; name: string; quantity: string; quotations: number }[]
}
export interface RegisterRow {
  id: number; quotationNumber: string; versionNo: number; quotationDate: string; validUntil?: string; customerName: string
  createdByName?: string; status: QuotationStatus; currency: string; taxableAmount: string; totalTax: string; grandTotal: string
}
export interface SalesRow {
  userId: number; userName: string; currency: string; quotations: number; quoted: number; accepted: number; rejected: number
  quotedValue: string; acceptedValue: string; winRatePercent: string | null
}
export interface CustomerRow {
  customerId: number; customerName: string; currency: string; quotations: number; quoted: number; accepted: number
  quotedValue: string; acceptedValue: string; lastQuotationDate: string
}
export interface MachineRow {
  machineId: number | null; name: string; categoryName?: string; currency: string; quotations: number
  quantity: string; acceptedQuantity: string; taxableValue: string
}
export interface TaxRow {
  hsnCode: string; gstRate: string; currency: string; quotations: number; taxableAmount: string
  cgst: string; sgst: string; igst: string; totalTax: string
}
export interface AuditEntry {
  id: number; userId?: number; userName?: string; entityType: string; entityId?: number; action: string
  details?: string; ipAddress?: string; createdAt: string
}
