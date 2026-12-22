import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Button, Card, DatePicker, Input, Select, Space, Table, Typography } from 'antd'
import { DownloadOutlined } from '@ant-design/icons'
import type { Dayjs } from 'dayjs'
import { api, type Page } from '../../api/client'
import type { AuditEntry } from '../../api/reportTypes'
import { useAuth } from '../../auth/AuthContext'
import { ErrorState, PageHeader } from '../../components/common'
import { formatDateTime } from '../../utils/format'
import { usePdfActions } from '../quotations/QuotationDocuments'

function Details({ value }: { value?: string }) {
  if (!value) return null
  let text = value
  try {
    const parsed = JSON.parse(value) as Record<string, unknown>
    text = Object.entries(parsed).map(([k, v]) => `${k}: ${typeof v === 'object' ? JSON.stringify(v) : String(v)}`).join(' · ')
  } catch { /* plain text */ }
  return <Typography.Text style={{ fontSize: 12 }} ellipsis={{ tooltip: text }}>{text}</Typography.Text>
}

export function AuditLogPage() {
  const { can } = useAuth()
  const { download } = usePdfActions()
  const [entityType, setEntityType] = useState<string>()
  const [action, setAction] = useState('')
  const [range, setRange] = useState<[Dayjs | null, Dayjs | null] | null>(null)
  const [page, setPage] = useState(0)
  const types = useQuery({ queryKey: ['audit-entity-types'], queryFn: () => api.get<string[]>('/audit-logs/entity-types') })
  const params = {
    entityType, action: action.trim().toUpperCase() || undefined,
    from: range?.[0]?.format('YYYY-MM-DD'), to: range?.[1]?.format('YYYY-MM-DD'),
  }
  const logs = useQuery({
    queryKey: ['audit-logs', params, page],
    queryFn: () => api.get<Page<AuditEntry>>('/audit-logs', { params: { ...params, page, size: 50 } }),
    placeholderData: keepPreviousData,
  })
  const exportCsv = () => {
    const qs = new URLSearchParams(Object.entries(params).filter(([, v]) => v != null).map(([k, v]) => [k, String(v)]))
    download(`/audit-logs/export?${qs}`, 'textilequote-audit-log.csv')
  }
  return (
    <>
      <PageHeader title="Audit history" subtitle="Every change to company data, quotations and settings, with who made it."
        actions={can('EXPORT_REPORTS') && <Button icon={<DownloadOutlined />} onClick={exportCsv}>Export CSV</Button>} />
      <Card>
        <Space wrap style={{ marginBottom: 12 }}>
          <Select allowClear placeholder="All records" style={{ minWidth: 180 }} value={entityType} loading={types.isLoading}
            onChange={(v) => { setEntityType(v); setPage(0) }} options={(types.data ?? []).map((t) => ({ value: t, label: t }))} />
          <Input.Search allowClear placeholder="Action, e.g. ISSUED" style={{ width: 220 }} onSearch={(v) => { setAction(v); setPage(0) }} />
          <DatePicker.RangePicker value={range} onChange={(v) => { setRange(v); setPage(0) }} />
        </Space>
        {logs.isError ? <ErrorState error={logs.error} onRetry={() => logs.refetch()} /> : (
          <Table<AuditEntry> size="small" rowKey="id" loading={logs.isFetching} dataSource={logs.data?.content} scroll={{ x: 900 }}
            pagination={{ current: page + 1, pageSize: 50, total: logs.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false }}
            columns={[
              { title: 'Time', dataIndex: 'createdAt', width: 170, render: formatDateTime },
              { title: 'User', width: 160, render: (_, a) => a.userName ?? <span className="muted">{a.userId ? `#${a.userId}` : 'System'}</span> },
              { title: 'Record', width: 170, render: (_, a) => <>{a.entityType}{a.entityId != null && <span className="muted"> #{a.entityId}</span>}</> },
              { title: 'Action', dataIndex: 'action', width: 190 },
              { title: 'Details', render: (_, a) => <Details value={a.details} /> },
              { title: 'IP', dataIndex: 'ipAddress', width: 120 },
            ]} />
        )}
      </Card>
    </>
  )
}
