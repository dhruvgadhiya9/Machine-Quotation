import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { Button, Card, Col, DatePicker, List, Row, Space, Statistic, Table, Typography } from 'antd'
import { IdcardOutlined, PlusOutlined, SettingOutlined, ToolOutlined } from '@ant-design/icons'
import dayjs, { type Dayjs } from 'dayjs'
import { useAuth } from '../../auth/AuthContext'
import { api } from '../../api/client'
import type { Amount, Dashboard } from '../../api/reportTypes'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { formatDate, formatMoney, formatNumber } from '../../utils/format'
import { TrendChart } from './TrendChart'

function Amounts({ values, primary }: { values: Amount[]; primary: string }) {
  if (values.length === 0) return <span>{formatMoney(0, primary)}</span>
  return (
    <Space orientation="vertical" size={0}>
      {values.map((a) => <span key={a.currency}>{formatMoney(a.amount, a.currency)}</span>)}
    </Space>
  )
}

function Kpi({ title, children, hint }: { title: string; children: React.ReactNode; hint?: React.ReactNode }) {
  return (
    <Card size="small" style={{ height: '100%' }}>
      <div className="muted" style={{ fontSize: 13 }}>{title}</div>
      <div style={{ fontSize: 22, fontWeight: 600, lineHeight: 1.3, marginTop: 4 }}>{children}</div>
      {hint && <div className="muted" style={{ fontSize: 12, marginTop: 4 }}>{hint}</div>}
    </Card>
  )
}

export function DashboardPage() {
  const { user, can } = useAuth()
  const canSeeQuotations = can('VIEW_ALL_QUOTATIONS') || can('VIEW_OWN_QUOTATIONS')
  const [range, setRange] = useState<[Dayjs, Dayjs]>([dayjs().subtract(29, 'day'), dayjs()])
  const dashboard = useQuery({
    queryKey: ['dashboard', range[0].format('YYYY-MM-DD'), range[1].format('YYYY-MM-DD')],
    queryFn: () => api.get<Dashboard>('/dashboard', { params: { from: range[0].format('YYYY-MM-DD'), to: range[1].format('YYYY-MM-DD') } }),
    enabled: canSeeQuotations,
  })

  const links = [
    { to: '/machines', title: 'Machine catalogue', text: 'Machines, specifications, images and brochures', icon: <ToolOutlined />, perm: 'VIEW_MACHINES' },
    { to: '/settings', title: 'Company profile & settings', text: 'Branding, bank details and quotation numbering', icon: <SettingOutlined />, perm: 'VIEW_COMPANY' },
    { to: '/employees', title: 'Employees', text: 'Invite your sales team and assign roles', icon: <IdcardOutlined />, perm: 'VIEW_USERS' },
  ].filter((l) => can(l.perm))

  const header = (
    <PageHeader
      title={`Welcome, ${user?.fullName}`}
      subtitle={user?.company.name}
      actions={canSeeQuotations && (
        <>
          <DatePicker.RangePicker allowClear={false} value={range} disabledDate={(d) => d.isAfter(dayjs(), 'day')}
            onChange={(v) => v && v[0] && v[1] && setRange([v[0], v[1]])}
            presets={[
              { label: 'Last 30 days', value: [dayjs().subtract(29, 'day'), dayjs()] },
              { label: 'This month', value: [dayjs().startOf('month'), dayjs()] },
              { label: 'Last 90 days', value: [dayjs().subtract(89, 'day'), dayjs()] },
              { label: 'This year', value: [dayjs().startOf('year'), dayjs()] },
            ]} />
          {can('CREATE_QUOTATIONS') && <Link to="/quotations/new"><Button type="primary" icon={<PlusOutlined />}>New quotation</Button></Link>}
        </>
      )}
    />
  )

  if (!canSeeQuotations) {
    return (
      <>
        {header}
        <Row gutter={[16, 16]}>
          {links.map((l) => (
            <Col xs={24} md={12} xl={8} key={l.to}>
              <Link to={l.to}>
                <Card hoverable>
                  <div style={{ fontSize: 24, color: '#1d3f72' }}>{l.icon}</div>
                  <Typography.Title level={5}>{l.title}</Typography.Title>
                  <Typography.Text type="secondary">{l.text}</Typography.Text>
                </Card>
              </Link>
            </Col>
          ))}
        </Row>
      </>
    )
  }

  if (dashboard.isLoading) return <>{header}<Loading /></>
  if (dashboard.isError) return <>{header}<ErrorState error={dashboard.error} onRetry={() => dashboard.refetch()} /></>
  const d = dashboard.data!
  const k = d.kpis
  const p = d.primaryCurrency

  return (
    <>
      {header}
      {!d.companyWide && <Typography.Paragraph type="secondary">Figures cover the quotations you created.</Typography.Paragraph>}
      <Row gutter={[16, 16]}>
        <Col xs={12} lg={6}><Kpi title="Quotations created" hint={`${k.quoted} issued to customers`}>{k.created}</Kpi></Col>
        <Col xs={12} lg={6}><Kpi title="Quoted value (issued)"><Amounts values={k.quotedValue} primary={p} /></Kpi></Col>
        <Col xs={12} lg={6}><Kpi title="Accepted value" hint={`${k.accepted} accepted`}><Amounts values={k.acceptedValue} primary={p} /></Kpi></Col>
        <Col xs={12} lg={6}>
          <Kpi title="Win rate" hint={`${k.accepted} won of ${k.accepted + k.rejected + k.expired} decided (accepted, rejected, expired)`}>
            {k.winRatePercent == null ? '—' : `${formatNumber(k.winRatePercent, 1)}%`}
          </Kpi>
        </Col>
        <Col xs={12} lg={6}><Kpi title="Open with customers" hint="Issued, sent or viewed, any date"><Amounts values={k.openPipeline} primary={p} /></Kpi></Col>
        <Col xs={12} lg={6}>
          <Kpi title={can('APPROVE_QUOTATIONS') ? 'Waiting for your approval' : 'Your quotations pending approval'}
            hint={can('APPROVE_QUOTATIONS') && k.pendingApprovals > 0 ? <Link to="/approvals">Review approvals</Link> : undefined}>
            {k.pendingApprovals}
          </Kpi>
        </Col>
        <Col xs={24} lg={12}>
          <Card size="small" style={{ height: '100%' }} title="By status">
            <Space wrap>
              {d.byStatus.length === 0 ? <span className="muted">No quotations in this period</span>
                : d.byStatus.map((s) => <Link key={s.status} to={`/quotations?status=${s.status}`}><Space size={4}><StatusTag status={s.status} /><b>{s.count}</b></Space></Link>)}
            </Space>
          </Card>
        </Col>

        <Col xs={24} xl={16}>
          <Card size="small" title={`Quoted value per month (${p}, last 12 months)`}>
            <TrendChart points={d.trend} currency={p} />
          </Card>
        </Col>
        <Col xs={24} xl={8}>
          <Card size="small" title="Expiring in the next 7 days" style={{ height: '100%' }}>
            <List size="small" dataSource={d.expiringSoon} locale={{ emptyText: 'Nothing expiring soon' }}
              renderItem={(q) => (
                <List.Item extra={<span className="muted">{formatDate(q.validUntil)}</span>}>
                  <div><Link to={`/quotations/${q.id}`}>{q.quotationNumber}</Link><div className="muted" style={{ fontSize: 12 }}>{q.customerName} · {formatMoney(q.grandTotal, q.currency)}</div></div>
                </List.Item>
              )} />
          </Card>
        </Col>

        <Col xs={24} xl={12}>
          <Card size="small" title="Recently updated">
            <Table size="small" rowKey="id" pagination={false} dataSource={d.recent} locale={{ emptyText: 'No quotations yet' }}
              columns={[
                { title: 'Quotation', render: (_, q) => <Link to={`/quotations/${q.id}`}>{q.quotationNumber}</Link> },
                { title: 'Customer', dataIndex: 'customerName', ellipsis: true },
                { title: 'Status', render: (_, q) => <StatusTag status={q.status} /> },
                { title: 'Value', align: 'right', render: (_, q) => formatMoney(q.grandTotal, q.currency) },
              ]} />
          </Card>
        </Col>
        <Col xs={24} md={12} xl={6}>
          <Card size="small" title={`Top customers (${p})`} style={{ height: '100%' }}>
            <List size="small" dataSource={d.topCustomers} locale={{ emptyText: 'No issued quotations' }}
              renderItem={(c) => (
                <List.Item extra={formatMoney(c.quotedValue, p)}>
                  <div><Link to={`/customers/${c.customerId}`}>{c.customerName}</Link><div className="muted" style={{ fontSize: 12 }}>{c.quotations} quotation{c.quotations === 1 ? '' : 's'}</div></div>
                </List.Item>
              )} />
          </Card>
        </Col>
        <Col xs={24} md={12} xl={6}>
          <Card size="small" title="Most quoted machines" style={{ height: '100%' }}>
            <List size="small" dataSource={d.topMachines} locale={{ emptyText: 'No issued quotations' }}
              renderItem={(m) => (
                <List.Item extra={<Statistic value={m.quantity} suffix="units" styles={{ content: { fontSize: 14 } }} />}>
                  <div><Link to={`/machines/${m.machineId}`}>{m.name}</Link><div className="muted" style={{ fontSize: 12 }}>{m.quotations} quotation{m.quotations === 1 ? '' : 's'}</div></div>
                </List.Item>
              )} />
          </Card>
        </Col>
      </Row>
    </>
  )
}
