import { useState } from 'react'
import { Link } from 'react-router-dom'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Button, Card, DatePicker, Select, Space, Table, Tabs } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import { DownloadOutlined } from '@ant-design/icons'
import dayjs, { type Dayjs } from 'dayjs'
import { api, type Page } from '../../api/client'
import { QUOTATION_STATUSES, type QuotationStatus } from '../../api/types'
import type { CustomerRow, MachineRow, RegisterRow, SalesRow, TaxRow } from '../../api/reportTypes'
import { useAuth } from '../../auth/AuthContext'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'
import { formatDate, formatMoney, formatNumber } from '../../utils/format'
import { usePdfActions } from '../quotations/QuotationDocuments'

type ReportType = 'quotations' | 'sales' | 'customers' | 'machines' | 'tax'

interface Filters { from: string; to: string; createdBy?: number; status?: string }

function SummaryTable<T extends object>({ type, filters, columns, rowKey }: {
  type: Exclude<ReportType, 'quotations'>; filters: Filters; columns: ColumnsType<T>; rowKey: (r: T) => string
}) {
  const q = useQuery({
    queryKey: ['report', type, filters],
    queryFn: () => api.get<T[]>(`/reports/${type}`, { params: filters }),
    placeholderData: keepPreviousData,
  })
  if (q.isError) return <ErrorState error={q.error} onRetry={() => q.refetch()} />
  return <Table<T> size="small" rowKey={rowKey} loading={q.isFetching} dataSource={q.data} columns={columns} pagination={{ pageSize: 50, hideOnSinglePage: true }} scroll={{ x: 900 }} />
}

function Register({ filters }: { filters: Filters }) {
  const [page, setPage] = useState(0)
  const q = useQuery({
    queryKey: ['report', 'quotations', filters, page],
    queryFn: () => api.get<Page<RegisterRow>>('/reports/quotations', { params: { ...filters, page, size: 50 } }),
    placeholderData: keepPreviousData,
  })
  if (q.isError) return <ErrorState error={q.error} onRetry={() => q.refetch()} />
  return (
    <Table<RegisterRow> size="small" rowKey="id" loading={q.isFetching} dataSource={q.data?.content} scroll={{ x: 1100 }}
      pagination={{ current: page + 1, pageSize: 50, total: q.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false }}
      columns={[
        { title: 'Quotation', render: (_, r) => <><Link to={`/quotations/${r.id}`}>{r.quotationNumber}</Link> <span className="muted">V{r.versionNo}</span></> },
        { title: 'Date', dataIndex: 'quotationDate', render: formatDate },
        { title: 'Customer', dataIndex: 'customerName', ellipsis: true },
        { title: 'Sales person', dataIndex: 'createdByName' },
        { title: 'Status', render: (_, r) => <StatusTag status={r.status} /> },
        { title: 'Taxable', align: 'right', render: (_, r) => formatMoney(r.taxableAmount, r.currency) },
        { title: 'Tax', align: 'right', render: (_, r) => formatMoney(r.totalTax, r.currency) },
        { title: 'Grand total', align: 'right', render: (_, r) => <b>{formatMoney(r.grandTotal, r.currency)}</b> },
        { title: 'Valid until', dataIndex: 'validUntil', render: formatDate },
      ]} />
  )
}

const pct = (v: string | null) => (v == null ? '—' : `${formatNumber(v, 1)}%`)

export function ReportsPage() {
  const { can } = useAuth()
  const { download } = usePdfActions()
  const [tab, setTab] = useState<ReportType>('quotations')
  const [range, setRange] = useState<[Dayjs, Dayjs]>([dayjs().startOf('month'), dayjs()])
  const [status, setStatus] = useState<QuotationStatus[]>([])
  const [createdBy, setCreatedBy] = useState<number>()
  const users = useQuery({
    queryKey: ['users-for-reports'],
    queryFn: () => api.get<Page<{ id: number; fullName: string }>>('/users', { params: { size: 100 } }),
    enabled: can('VIEW_USERS'),
  })
  const filters: Filters = {
    from: range[0].format('YYYY-MM-DD'), to: range[1].format('YYYY-MM-DD'), createdBy,
    status: status.length ? status.join(',') : undefined,
  }
  const exportCsv = () => {
    const params = new URLSearchParams(Object.entries(filters).filter(([, v]) => v != null).map(([k, v]) => [k, String(v)]))
    download(`/reports/${tab}/export?${params}`, `textilequote-${tab}-${filters.from}-to-${filters.to}.csv`)
  }

  return (
    <>
      <PageHeader title="Reports" subtitle="Figures come from the current version of each quotation. Amounts are shown per currency."
        actions={can('EXPORT_REPORTS') && <Button icon={<DownloadOutlined />} onClick={exportCsv}>Export CSV</Button>} />
      <Card>
        <Space wrap style={{ marginBottom: 12 }}>
          <DatePicker.RangePicker allowClear={false} value={range} onChange={(v) => v && v[0] && v[1] && setRange([v[0], v[1]])}
            presets={[
              { label: 'This month', value: [dayjs().startOf('month'), dayjs()] },
              { label: 'Last month', value: [dayjs().subtract(1, 'month').startOf('month'), dayjs().subtract(1, 'month').endOf('month')] },
              { label: 'This quarter', value: [dayjs().startOf('month').subtract(dayjs().month() % 3, 'month'), dayjs()] },
              { label: 'Financial year', value: [dayjs().month() >= 3 ? dayjs().month(3).startOf('month') : dayjs().subtract(1, 'year').month(3).startOf('month'), dayjs()] },
            ]} />
          <Select mode="multiple" allowClear placeholder="All statuses" style={{ minWidth: 220 }} value={status} onChange={setStatus}
            options={QUOTATION_STATUSES.map((s) => ({ value: s, label: s.replace('_', ' ').toLowerCase().replace(/^\w/, (c) => c.toUpperCase()) }))} />
          {can('VIEW_USERS') && (
            <Select allowClear placeholder="All sales people" style={{ minWidth: 200 }} value={createdBy} onChange={setCreatedBy}
              showSearch={{ optionFilterProp: 'label' }} options={(users.data?.content ?? []).map((u) => ({ value: u.id, label: u.fullName }))} />
          )}
        </Space>
        <Tabs activeKey={tab} onChange={(k) => setTab(k as ReportType)} destroyOnHidden items={[
          { key: 'quotations', label: 'Quotation register', children: <Register filters={filters} /> },
          {
            key: 'sales', label: 'Sales team',
            children: <SummaryTable<SalesRow> type="sales" filters={filters} rowKey={(r) => `${r.userId}-${r.currency}`} columns={[
              { title: 'Sales person', dataIndex: 'userName' },
              { title: 'Currency', dataIndex: 'currency' },
              { title: 'Quotations', dataIndex: 'quotations', align: 'right' },
              { title: 'Issued', dataIndex: 'quoted', align: 'right' },
              { title: 'Accepted', dataIndex: 'accepted', align: 'right' },
              { title: 'Quoted value', align: 'right', render: (_, r) => formatMoney(r.quotedValue, r.currency) },
              { title: 'Accepted value', align: 'right', render: (_, r) => formatMoney(r.acceptedValue, r.currency) },
              { title: 'Win rate', align: 'right', render: (_, r) => pct(r.winRatePercent) },
            ]} />,
          },
          {
            key: 'customers', label: 'Customers',
            children: <SummaryTable<CustomerRow> type="customers" filters={filters} rowKey={(r) => `${r.customerId}-${r.currency}`} columns={[
              { title: 'Customer', render: (_, r) => <Link to={`/customers/${r.customerId}`}>{r.customerName}</Link> },
              { title: 'Currency', dataIndex: 'currency' },
              { title: 'Quotations', dataIndex: 'quotations', align: 'right' },
              { title: 'Issued', dataIndex: 'quoted', align: 'right' },
              { title: 'Accepted', dataIndex: 'accepted', align: 'right' },
              { title: 'Quoted value', align: 'right', render: (_, r) => formatMoney(r.quotedValue, r.currency) },
              { title: 'Accepted value', align: 'right', render: (_, r) => formatMoney(r.acceptedValue, r.currency) },
              { title: 'Last quotation', dataIndex: 'lastQuotationDate', render: formatDate },
            ]} />,
          },
          {
            key: 'machines', label: 'Machines',
            children: <SummaryTable<MachineRow> type="machines" filters={filters} rowKey={(r) => `${r.machineId}-${r.currency}`} columns={[
              { title: 'Machine', render: (_, r) => r.machineId ? <Link to={`/machines/${r.machineId}`}>{r.name}</Link> : r.name },
              { title: 'Category', dataIndex: 'categoryName' },
              { title: 'Currency', dataIndex: 'currency' },
              { title: 'Quotations', dataIndex: 'quotations', align: 'right' },
              { title: 'Qty quoted', dataIndex: 'quantity', align: 'right' },
              { title: 'Qty accepted', dataIndex: 'acceptedQuantity', align: 'right' },
              { title: 'Taxable value', align: 'right', render: (_, r) => formatMoney(r.taxableValue, r.currency) },
            ]} />,
          },
          {
            key: 'tax', label: 'GST summary',
            children: <SummaryTable<TaxRow> type="tax" filters={filters} rowKey={(r) => `${r.hsnCode}-${r.gstRate}-${r.currency}`} columns={[
              { title: 'HSN/SAC', render: (_, r) => r.hsnCode || '—' },
              { title: 'GST rate', align: 'right', render: (_, r) => `${r.gstRate}%` },
              { title: 'Currency', dataIndex: 'currency' },
              { title: 'Quotations', dataIndex: 'quotations', align: 'right' },
              { title: 'Taxable value', align: 'right', render: (_, r) => formatMoney(r.taxableAmount, r.currency) },
              { title: 'CGST', align: 'right', render: (_, r) => formatMoney(r.cgst, r.currency) },
              { title: 'SGST', align: 'right', render: (_, r) => formatMoney(r.sgst, r.currency) },
              { title: 'IGST', align: 'right', render: (_, r) => formatMoney(r.igst, r.currency) },
              { title: 'Total tax', align: 'right', render: (_, r) => <b>{formatMoney(r.totalTax, r.currency)}</b> },
            ]} />,
          },
        ]} />
      </Card>
    </>
  )
}
