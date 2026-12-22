import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { vi } from 'vitest'
import { api } from '../../api/client'
import type { Machine } from '../../api/types'
import { renderWithProviders } from '../../test/utils'
import { MachineForm } from './MachineForm'

const fields = [
  { id: 1, categoryId: 5, fieldKey: 'diameter', label: 'Diameter', fieldType: 'DECIMAL', unit: 'inch', required: true, options: [], displayOrder: 10, showInPdf: true, active: true },
  { id: 2, categoryId: 5, fieldKey: 'fabric_type', label: 'Fabric type', fieldType: 'DROPDOWN', required: false, options: ['Rib', 'Interlock'], displayOrder: 20, showInPdf: true, active: true },
  { id: 3, categoryId: 5, fieldKey: 'old', label: 'Old field', fieldType: 'TEXT', required: true, options: [], displayOrder: 30, showInPdf: true, active: false },
]

afterEach(() => vi.restoreAllMocks())

function mockGets() {
  vi.spyOn(api, 'get').mockImplementation(async (url: string) => {
    if (url === '/machine-categories') return [{ id: 5, code: 'KNITTING', name: 'Knitting Machines', displayOrder: 10, status: 'ACTIVE', version: 0 }]
    if (url === '/tax-rates') return [{ id: 1, name: 'GST 18%', rate: '18.00', classification: 'TAXABLE', active: true }]
    if (url === '/accessories') return { content: [], page: 0, size: 100, totalElements: 0, totalPages: 0 }
    if (url === '/machine-categories/5/fields') return fields
    throw new Error('unexpected ' + url)
  })
}

const existing = {
  id: 9, machineCode: 'M-00001', name: 'SJ Knitting', category: { id: 5, name: 'Knitting Machines' }, standardPrice: '2450000.00',
  currency: 'INR', pricingType: 'TAX_EXCLUSIVE', gstRate: '18.00', gstClassification: 'TAXABLE', unit: 'Nos', status: 'ACTIVE',
  specifications: [], images: [], documents: [], accessories: [], createdAt: '', updatedAt: '', version: 3,
} as unknown as Machine

it('renders the category specification fields and enforces required ones', async () => {
  mockGets()
  const put = vi.spyOn(api, 'put')
  renderWithProviders(<MachineForm machine={existing} onSaved={() => {}} onCancel={() => {}} />)
  expect(await screen.findByLabelText('Diameter (inch)')).toBeInTheDocument()
  expect(screen.queryByText('Old field')).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: /save changes/i }))
  expect(await screen.findByText('Diameter is required')).toBeInTheDocument()
  expect(put).not.toHaveBeenCalled()
})

it('sends prices as decimal strings and only active specification values', async () => {
  mockGets()
  const onSaved = vi.fn()
  const put = vi.spyOn(api, 'put').mockResolvedValue({ ...existing })
  renderWithProviders(<MachineForm machine={existing} onSaved={onSaved} onCancel={() => {}} />)
  await userEvent.type(await screen.findByLabelText('Diameter (inch)'), '34.5')
  await userEvent.click(screen.getByRole('button', { name: /save changes/i }))
  await waitFor(() => expect(onSaved).toHaveBeenCalled())
  expect(put.mock.calls[0][0]).toBe('/machines/9')
  expect(put.mock.calls[0][1]).toMatchObject({ standardPrice: '2450000.00', gstRate: '18.00', specifications: { diameter: '34.5' }, version: 3 })
})
