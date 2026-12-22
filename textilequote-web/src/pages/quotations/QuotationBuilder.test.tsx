import { screen, waitFor } from '@testing-library/react'
import { vi } from 'vitest'
import { api } from '../../api/client'
import { renderWithProviders } from '../../test/utils'
import { QuotationBuilderPage, toRequest } from './QuotationBuilderPage'

afterEach(() => vi.restoreAllMocks())

it('strips client-only keys and blank strings from the request', () => {
  const req = toRequest({
    customerId: 5, subject: '  ', documentDiscountType: 'NONE', documentDiscountValue: '',
    items: [{ _key: 1, itemType: 'MACHINE', machineId: 9, quantity: '2', unitPrice: '1250000.00', discountValue: '', description: '' }],
  })
  expect(req.subject).toBeUndefined()
  expect(req.documentDiscountValue).toBeUndefined()
  expect(req.items[0]).toEqual({ itemType: 'MACHINE', machineId: 9, quantity: '2', unitPrice: '1250000.00', discountValue: undefined, description: '' })
  expect('_key' in req.items[0]).toBe(false)
})

it('shows totals calculated by the backend, never computed locally', async () => {
  vi.spyOn(api, 'get').mockImplementation(async (url: string) => {
    if (url === '/quotations/defaults') return { quotationDate: '2026-12-22', validUntil: '2027-01-21', currency: 'INR', templateCode: 'STANDARD_QUOTATION', roundOff: true, approvalRequired: false, supplyType: 'DOMESTIC', supplierRegistered: true, paymentTerms: '50% advance' }
    if (url === '/customers/5') return { id: 5, companyName: 'Surat Knits', customerCode: 'CUST-00001', addresses: [], contacts: [], status: 'ACTIVE' }
    if (url === '/customers') return { content: [], totalElements: 0 }
    return []
  })
  const post = vi.spyOn(api, 'post').mockResolvedValue({
    versionNo: 1, locked: false, quotationDate: '2026-12-22', currency: 'INR', templateCode: 'STANDARD_QUOTATION', customerId: 5, customerName: 'Surat Knits',
    supplyType: 'DOMESTIC', taxTreatment: 'INTRA_STATE', documentDiscountType: 'NONE', documentDiscountValue: '0.00', roundOffEnabled: true, items: [], taxSummary: [], version: 0,
    totals: { subTotal: '0.00', itemDiscountTotal: '0.00', documentDiscountTotal: '0.00', totalDiscount: '0.00', taxableAmount: '0.00', cgstTotal: '1.00', sgstTotal: '1.00', igstTotal: '0.00', totalTax: '2.00', roundOff: '0.00', grandTotal: '777.00', amountInWords: 'Rupees Seven Hundred Seventy Seven Only' },
  })
  renderWithProviders(<QuotationBuilderPage />, '/quotations/new?customerId=5')
  await waitFor(() => expect(post).toHaveBeenCalled(), { timeout: 3000 })
  expect(post.mock.calls[0][0]).toBe('/quotations/calculate')
  expect(post.mock.calls[0][1]).toMatchObject({ customerId: 5, paymentTerms: '50% advance', items: [] })
  expect(await screen.findByText('Rupees Seven Hundred Seventy Seven Only', undefined, { timeout: 3000 })).toBeInTheDocument()
  expect(screen.getByText('Intra-state · CGST + SGST')).toBeInTheDocument()
})
