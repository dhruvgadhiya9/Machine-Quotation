import { screen } from '@testing-library/react'
import { vi } from 'vitest'
import { api } from '../../api/client'
import type { Quotation, QuotationActions } from '../../api/types'
import { renderWithProviders } from '../../test/utils'
import { QuotationActionsBar } from './QuotationActions'

afterEach(() => vi.restoreAllMocks())

const none: QuotationActions = { canEdit: false, canSubmit: false, canIssue: false, canApprove: false, canRevise: false, canCancel: false, canMarkSent: false, canRecordOutcome: false, canDownload: false }
const quotation = (status: Quotation['status'], actions: Partial<QuotationActions>) =>
  ({ id: 1, quotationNumber: 'QT-2026-0001', status, currentVersionNo: 1, createdBy: { id: 2, name: 'Exec' }, actions: { ...none, ...actions } }) as unknown as Quotation

it('shows only the actions the backend allows', () => {
  renderWithProviders(<QuotationActionsBar quotation={quotation('DRAFT', { canSubmit: true })} />)
  expect(screen.getByRole('button', { name: /submit for approval/i })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /issue quotation/i })).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /revise/i })).not.toBeInTheDocument()
})

it('offers approve and reject to an approver of a pending quotation', async () => {
  vi.spyOn(api, 'get').mockResolvedValue([{ id: 9, status: 'PENDING', canDecide: true }])
  renderWithProviders(<QuotationActionsBar quotation={quotation('PENDING_APPROVAL', { canApprove: true })} />)
  expect(await screen.findByRole('button', { name: /approve/i })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /reject/i })).toBeInTheDocument()
})

it('issued quotations can be sent and revised but not edited', () => {
  renderWithProviders(<QuotationActionsBar quotation={quotation('ISSUED', { canMarkSent: true, canRevise: true, canRecordOutcome: true })} />)
  expect(screen.getByRole('button', { name: /mark as sent/i })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /revise/i })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /submit/i })).not.toBeInTheDocument()
})
