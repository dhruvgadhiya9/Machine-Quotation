import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { vi } from 'vitest'
import { ApiError, api } from '../../api/client'
import { renderWithProviders } from '../../test/utils'
import { CustomerForm } from './CustomerForm'

afterEach(() => vi.restoreAllMocks())

it('validates required fields before calling the API', async () => {
  const post = vi.spyOn(api, 'post')
  renderWithProviders(<CustomerForm onSaved={() => {}} />)
  await userEvent.click(screen.getByRole('button', { name: /create customer/i }))
  expect(await screen.findByText('Company name is required')).toBeInTheDocument()
  expect(screen.getByText('Address line is required')).toBeInTheDocument()
  expect(post).not.toHaveBeenCalled()
})

it('rejects an invalid GSTIN on the client', async () => {
  renderWithProviders(<CustomerForm onSaved={() => {}} />)
  await userEvent.type(screen.getByLabelText(/company \/ customer name/i), 'Shree Fabrics')
  await userEvent.type(screen.getByLabelText(/^GSTIN/i), '12345')
  await userEvent.click(screen.getByRole('button', { name: /create customer/i }))
  expect(await screen.findByText('Invalid GSTIN')).toBeInTheDocument()
})

it('creates a customer and asks for confirmation on a possible duplicate', async () => {
  const onSaved = vi.fn()
  const post = vi
    .spyOn(api, 'post')
    .mockRejectedValueOnce(new ApiError(409, 'Possible duplicate of Shree Fabrics (CUST-00001). Confirm to save anyway.', [{ field: 'confirmDuplicate', message: 'dup' }]))
    .mockResolvedValueOnce({ id: 7, customerCode: 'CUST-00002' })

  renderWithProviders(<CustomerForm onSaved={onSaved} />)
  await userEvent.type(screen.getByLabelText(/company \/ customer name/i), 'Shree Fabrics')
  await userEvent.type(screen.getByLabelText(/address line 1/i), 'Plot 12, MIDC')
  await userEvent.click(screen.getByRole('button', { name: /create customer/i }))

  expect(await screen.findByText(/possible duplicate/i)).toBeInTheDocument()
  expect(post).toHaveBeenCalledTimes(1)
  expect(post.mock.calls[0][1]).toMatchObject({ companyName: 'Shree Fabrics', confirmDuplicate: false, addresses: [{ addressType: 'BILLING', line1: 'Plot 12, MIDC' }] })

  await userEvent.click(screen.getByRole('button', { name: /save anyway/i }))
  await waitFor(() => expect(onSaved).toHaveBeenCalled())
  expect(post.mock.calls[1][1]).toMatchObject({ confirmDuplicate: true })
})
