import { screen } from '@testing-library/react'
import { vi } from 'vitest'
import { api } from '../../api/client'
import type { Quotation } from '../../api/types'
import { renderWithProviders } from '../../test/utils'
import { DocumentsCard } from './QuotationDocuments'

afterEach(() => vi.restoreAllMocks())

const quotation = (canDownload: boolean) =>
  ({ id: 4, quotationNumber: 'QT-2026-0004', status: 'ISSUED', actions: { canDownload } }) as unknown as Quotation

it('lists issued PDFs with their hash and offers download and sharing', async () => {
  vi.spyOn(api, 'get').mockResolvedValue([{ id: 1, versionNo: 1, templateCode: 'STANDARD_QUOTATION', sha256: 'ab'.repeat(32), createdAt: '2026-12-22T10:00:00Z', shared: false }])
  renderWithProviders(<DocumentsCard quotation={quotation(true)} />)
  expect(await screen.findByText('V1')).toBeInTheDocument()
  expect(screen.getByText(/SHA-256 abababab/)).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /download/i })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /share/i })).toBeInTheDocument()
})

it('hides downloads without the download permission', async () => {
  vi.spyOn(api, 'get').mockResolvedValue([{ id: 1, versionNo: 1, templateCode: 'STANDARD_QUOTATION', sha256: 'cd'.repeat(32), createdAt: '2026-12-22T10:00:00Z', shared: false }])
  renderWithProviders(<DocumentsCard quotation={quotation(false)} />)
  expect(await screen.findByText('V1')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /download/i })).not.toBeInTheDocument()
})
