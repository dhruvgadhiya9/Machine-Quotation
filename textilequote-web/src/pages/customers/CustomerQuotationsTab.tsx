import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Card } from 'antd'
import { api, type Page } from '../../api/client'
import type { QuotationSummary } from '../../api/types'
import { ErrorState } from '../../components/common'
import { QuotationTable } from '../quotations/QuotationsPage'

export function CustomerQuotationsTab({ customerId }: { customerId: number }) {
  const [page, setPage] = useState(0)
  const list = useQuery({
    queryKey: ['quotations', 'customer', customerId, page],
    queryFn: () => api.get<Page<QuotationSummary>>(`/customers/${customerId}/quotations`, { params: { page, size: 20 } }),
    placeholderData: keepPreviousData,
  })
  return (
    <Card>
      {list.isError ? <ErrorState error={list.error} /> : (
        <QuotationTable hideCustomer data={list.data?.content} loading={list.isFetching} page={page} total={list.data?.totalElements} onPage={setPage} />
      )}
    </Card>
  )
}
