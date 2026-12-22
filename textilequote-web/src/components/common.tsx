import type { ReactNode } from 'react'
import { Alert, Button, Empty, Result, Spin, Tag } from 'antd'
import { ApiError } from '../api/client'

export function PageHeader({ title, subtitle, actions }: { title: ReactNode; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="page-header">
      <div>
        <h2>{title}</h2>
        {subtitle && <div className="muted" style={{ marginTop: 4 }}>{subtitle}</div>}
      </div>
      {actions && <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>{actions}</div>}
    </div>
  )
}

export function Loading() {
  return (
    <div style={{ padding: 48, textAlign: 'center' }}>
      <Spin size="large" />
    </div>
  )
}

export function ErrorState({ error, onRetry }: { error: unknown; onRetry?: () => void }) {
  const status = error instanceof ApiError ? error.status : 0
  if (status === 403) {
    return <Result status="403" title="Access denied" subTitle="You do not have permission to view this page." />
  }
  if (status === 404) {
    return <Result status="404" title="Not found" subTitle="This record does not exist or was removed." />
  }
  return (
    <Alert
      type="error"
      showIcon
      title="Could not load data"
      description={error instanceof Error ? error.message : String(error)}
      action={onRetry && <Button size="small" onClick={onRetry}>Retry</Button>}
    />
  )
}

export function EmptyState({ description, action }: { description: string; action?: ReactNode }) {
  return (
    <Empty description={description} style={{ padding: 32 }}>
      {action}
    </Empty>
  )
}

const statusColors: Record<string, string> = {
  ACTIVE: 'green',
  INACTIVE: 'default',
  DRAFT: 'default',
  PENDING_APPROVAL: 'gold',
  APPROVED: 'cyan',
  ISSUED: 'blue',
  SENT: 'geekblue',
  VIEWED: 'purple',
  ACCEPTED: 'green',
  REJECTED: 'red',
  EXPIRED: 'orange',
  CANCELLED: 'default',
  PENDING: 'gold',
}

export function StatusTag({ status }: { status: string }) {
  return <Tag color={statusColors[status] ?? 'default'}>{status.replace(/_/g, ' ')}</Tag>
}
