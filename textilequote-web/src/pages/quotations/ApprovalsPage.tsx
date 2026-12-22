import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Segmented, Space, Table } from 'antd'
import { api, type Page } from '../../api/client'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'
import { formatDateTime, formatMoney } from '../../utils/format'
import { TextDialog, type ApprovalInfo } from './QuotationActions'

export function ApprovalsPage() {
  const navigate = useNavigate()
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const [status, setStatus] = useState<'PENDING' | 'ALL'>('PENDING')
  const [page, setPage] = useState(0)
  const [dialog, setDialog] = useState<{ approval: ApprovalInfo; approve: boolean } | null>(null)
  const list = useQuery({
    queryKey: ['approvals', status, page],
    queryFn: () => api.get<Page<ApprovalInfo>>('/approvals', { params: { status: status === 'ALL' ? undefined : status, page, size: 20 } }),
    placeholderData: keepPreviousData,
  })
  const decide = async (a: ApprovalInfo, approve: boolean, text?: string) => {
    try {
      await api.post(`/approvals/${a.id}/${approve ? 'approve' : 'reject'}`, approve ? { comment: text } : { reason: text })
      message.success(approve ? `${a.quotationNumber} approved` : `${a.quotationNumber} returned to draft`)
      setDialog(null)
      queryClient.invalidateQueries({ queryKey: ['approvals'] })
      queryClient.invalidateQueries({ queryKey: ['quotation', String(a.quotationId)] })
      queryClient.invalidateQueries({ queryKey: ['quotations'] })
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    }
  }
  return (
    <>
      <PageHeader title="Approvals" subtitle="Quotations waiting for a decision. You cannot approve your own quotations." />
      <Card>
        <Segmented style={{ marginBottom: 16 }} value={status} onChange={(v) => { setStatus(v as 'PENDING' | 'ALL'); setPage(0) }}
          options={[{ value: 'PENDING', label: 'Pending' }, { value: 'ALL', label: 'All requests' }]} />
        {list.isError ? <ErrorState error={list.error} onRetry={() => list.refetch()} /> : (
          <Table<ApprovalInfo>
            rowKey="id"
            loading={list.isFetching}
            dataSource={list.data?.content}
            scroll={{ x: 1000 }}
            pagination={{ current: page + 1, pageSize: 20, total: list.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false }}
            columns={[
              { title: 'Quotation', render: (_, a) => <><Link to={`/quotations/${a.quotationId}`}>{a.quotationNumber}</Link> <span className="muted">V{a.versionNo}</span><div className="muted">{a.customerName}</div></> },
              { title: 'Quoted value', align: 'right', render: (_, a) => formatMoney(a.grandTotal, a.currency) },
              { title: 'Submitted', render: (_, a) => <>{a.submittedBy.name}<div className="muted">{formatDateTime(a.submittedAt)}</div>{a.submitComment && <div style={{ fontSize: 12 }}>{a.submitComment}</div>}</> },
              { title: 'Approver', render: (_, a) => a.approver?.name ?? <span className="muted">Any approver</span> },
              { title: 'Status', render: (_, a) => <><StatusTag status={a.status} />{a.decidedBy && <div className="muted" style={{ fontSize: 12 }}>{a.decidedBy.name} · {formatDateTime(a.decidedAt)}</div>}{a.decisionComment && <div style={{ fontSize: 12 }}>{a.decisionComment}</div>}</> },
              {
                title: '',
                width: 230,
                render: (_, a) => (
                  <Space>
                    <Button size="small" onClick={() => navigate(`/quotations/${a.quotationId}`)}>Review</Button>
                    {a.canDecide && <Button size="small" type="primary" onClick={() => setDialog({ approval: a, approve: true })}>Approve</Button>}
                    {a.canDecide && <Button size="small" danger onClick={() => setDialog({ approval: a, approve: false })}>Reject</Button>}
                  </Space>
                ),
              },
            ]}
          />
        )}
      </Card>
      {dialog && (
        <TextDialog
          title={`${dialog.approve ? 'Approve' : 'Reject'} ${dialog.approval.quotationNumber}`}
          label={dialog.approve ? 'Comment (optional)' : 'Reason'}
          required={!dialog.approve}
          danger={!dialog.approve}
          okText={dialog.approve ? 'Approve' : 'Reject'}
          onCancel={() => setDialog(null)}
          onSubmit={(text) => decide(dialog.approval, dialog.approve, text)}
        />
      )}
    </>
  )
}
