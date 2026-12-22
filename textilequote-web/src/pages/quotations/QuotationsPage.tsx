import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Button, Card, DatePicker, Input, Select, Space, Table } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import type { Dayjs } from 'dayjs'
import { api, type Page } from '../../api/client'
import { QUOTATION_STATUSES, type QuotationStatus, type QuotationSummary } from '../../api/types'
import { Can } from '../../auth/AuthContext'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'
import { formatDate, formatMoney } from '../../utils/format'

export function QuotationTable({ data, loading, page, total, onPage, onSort, hideCustomer }: {
  data?: QuotationSummary[]
  loading: boolean
  page: number
  total?: number
  onPage: (p: number) => void
  onSort?: (sort?: string) => void
  hideCustomer?: boolean
}) {
  const navigate = useNavigate()
  return (
    <Table<QuotationSummary>
      rowKey="id"
      loading={loading}
      dataSource={data}
      scroll={{ x: 900 }}
      onChange={(_, __, sorter) => {
        const s = Array.isArray(sorter) ? sorter[0] : sorter
        onSort?.(s?.order ? `${String(s.field)},${s.order === 'ascend' ? 'asc' : 'desc'}` : undefined)
      }}
      pagination={{ current: page + 1, pageSize: 20, total, onChange: (p) => onPage(p - 1), showSizeChanger: false, showTotal: (t) => `${t} quotations` }}
      onRow={(r) => ({ onClick: () => navigate(`/quotations/${r.id}`), style: { cursor: 'pointer' } })}
      columns={[
        { title: 'Number', dataIndex: 'quotationNumber', sorter: !!onSort, render: (v, r) => <><Link to={`/quotations/${r.id}`} onClick={(e) => e.stopPropagation()}>{v}</Link>{r.currentVersionNo > 1 && <span className="muted"> V{r.currentVersionNo}</span>}</> },
        ...(hideCustomer ? [] : [{ title: 'Customer', dataIndex: 'customerName', sorter: !!onSort }]),
        { title: 'Status', dataIndex: 'status', render: (s: QuotationStatus) => <StatusTag status={s} /> },
        { title: 'Date', dataIndex: 'quotationDate', sorter: !!onSort, render: formatDate },
        { title: 'Valid until', dataIndex: 'validUntil', sorter: !!onSort, render: formatDate },
        { title: 'Quoted value', dataIndex: 'grandTotal', sorter: !!onSort, align: 'right' as const, render: (v: string, r: QuotationSummary) => formatMoney(v, r.currency) },
        { title: 'Created by', render: (_: unknown, r: QuotationSummary) => r.createdBy.name },
      ]}
    />
  )
}

export function QuotationsPage() {
  const navigate = useNavigate()
  const [q, setQ] = useState('')
  const [searchParams] = useSearchParams()
  const [status, setStatus] = useState<QuotationStatus[]>(() => (searchParams.get('status')?.split(',').filter((s): s is QuotationStatus => (QUOTATION_STATUSES as readonly string[]).includes(s)) ?? []))
  const [range, setRange] = useState<[Dayjs | null, Dayjs | null] | null>(null)
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState<string>()
  const list = useQuery({
    queryKey: ['quotations', q, status, range?.[0]?.format('YYYY-MM-DD'), range?.[1]?.format('YYYY-MM-DD'), page, sort],
    queryFn: () => api.get<Page<QuotationSummary>>('/quotations', {
      params: { q: q || undefined, status: status.length ? status.join(',') : undefined, from: range?.[0]?.format('YYYY-MM-DD'), to: range?.[1]?.format('YYYY-MM-DD'), page, size: 20, sort },
    }),
    placeholderData: keepPreviousData,
  })
  return (
    <>
      <PageHeader title="Quotations" subtitle="Quoted values are offers, not revenue"
        actions={<Can perm="CREATE_QUOTATIONS"><Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/quotations/new')}>New quotation</Button></Can>} />
      <Card>
        <Space wrap style={{ marginBottom: 16 }}>
          <Input.Search placeholder="Number or customer" allowClear onSearch={(v) => { setQ(v); setPage(0) }} style={{ width: 240 }} />
          <Select mode="multiple" placeholder="Status" allowClear value={status} onChange={(v) => { setStatus(v); setPage(0) }} style={{ minWidth: 220 }}
            options={QUOTATION_STATUSES.map((s) => ({ value: s, label: s.replace(/_/g, ' ').toLowerCase() }))} />
          <DatePicker.RangePicker value={range} onChange={(v) => { setRange(v); setPage(0) }} format="DD MMM YYYY" />
        </Space>
        {list.isError ? <ErrorState error={list.error} onRetry={() => list.refetch()} /> : (
          <QuotationTable data={list.data?.content} loading={list.isFetching} page={page} total={list.data?.totalElements} onPage={setPage} onSort={setSort} />
        )}
      </Card>
    </>
  )
}
