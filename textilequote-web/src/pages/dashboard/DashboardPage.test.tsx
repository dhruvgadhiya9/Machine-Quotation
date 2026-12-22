import { screen } from '@testing-library/react'
import { vi } from 'vitest'
import { api } from '../../api/client'
import { renderWithProviders } from '../../test/utils'

vi.mock('../../auth/AuthContext', () => ({
  useAuth: () => ({ user: { fullName: 'Asha', company: { name: 'Demo Co' } }, can: (p: string) => ['VIEW_ALL_QUOTATIONS', 'CREATE_QUOTATIONS'].includes(p) }),
}))

const { DashboardPage } = await import('./DashboardPage')

afterEach(() => vi.restoreAllMocks())

it('shows backend figures per currency and a 12-month trend with a table view', async () => {
  vi.spyOn(api, 'get').mockResolvedValue({
    from: '2026-11-23', to: '2026-12-22', primaryCurrency: 'INR', companyWide: true,
    kpis: { created: 3, quoted: 2, accepted: 1, rejected: 0, expired: 1, winRatePercent: '50.0',
      quotedValue: [{ currency: 'INR', amount: '354000.00' }, { currency: 'USD', amount: '1200.00' }],
      acceptedValue: [{ currency: 'INR', amount: '118000.00' }], openPipeline: [], pendingApprovals: 0 },
    byStatus: [{ status: 'ACCEPTED', count: 1 }],
    trend: Array.from({ length: 12 }, (_, i) => ({ month: `2026-${String(i + 1).padStart(2, '0')}`, created: i === 11 ? 3 : 0, accepted: 0, quotedValue: i === 11 ? '354000.00' : '0', acceptedValue: '0' })),
    expiringSoon: [], recent: [], topCustomers: [], topMachines: [],
  })
  renderWithProviders(<DashboardPage />)
  expect(await screen.findByText('₹3,54,000.00')).toBeInTheDocument()
  expect(screen.getByText('$1,200.00')).toBeInTheDocument()
  expect(screen.getByText('50%')).toBeInTheDocument()
  expect(screen.getByRole('img', { name: /quoted value per month/i })).toBeInTheDocument()
})
