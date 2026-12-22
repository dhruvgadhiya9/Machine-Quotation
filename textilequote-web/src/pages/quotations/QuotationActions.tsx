import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Dropdown, Form, Input, Modal, Popconfirm, Select, Space } from 'antd'
import { CheckOutlined, CloseOutlined, CopyOutlined, DownOutlined, SafetyCertificateOutlined, SendOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import type { Quotation, QuotationStatus, UserSummary } from '../../api/types'

export interface ApprovalInfo {
  id: number
  quotationId: number
  quotationNumber: string
  customerName: string
  currency: string
  grandTotal: string
  versionNo: number
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN'
  submittedBy: { id: number; name: string }
  submitComment?: string
  approver?: { id: number; name: string }
  decidedBy?: { id: number; name: string }
  decidedAt?: string
  decisionComment?: string
  submittedAt: string
  canDecide: boolean
}

type Dialog =
  | { kind: 'submit' }
  | { kind: 'reject-approval'; approvalId: number }
  | { kind: 'approve'; approvalId: number }
  | { kind: 'outcome'; status: 'ACCEPTED' | 'REJECTED' }
  | { kind: 'cancel' }
  | { kind: 'revise' }

export function useQuotationMutation(quotationId: number) {
  const queryClient = useQueryClient()
  const { message } = App.useApp()
  return async (fn: () => Promise<Quotation>, success: string) => {
    try {
      const q = await fn()
      queryClient.setQueryData(['quotation', String(quotationId)], q)
      queryClient.invalidateQueries({ queryKey: ['quotation-history', String(quotationId)] })
      queryClient.invalidateQueries({ queryKey: ['quotation-approvals', quotationId] })
      queryClient.invalidateQueries({ queryKey: ['quotation-documents', quotationId] })
      queryClient.invalidateQueries({ queryKey: ['quotations'] })
      queryClient.invalidateQueries({ queryKey: ['approvals'] })
      message.success(success)
      return q
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
      return null
    }
  }
}

/** Workflow buttons; each one is shown only when the backend says the action is allowed. */
export function QuotationActionsBar({ quotation }: { quotation: Quotation }) {
  const q = quotation
  const a = q.actions
  const navigate = useNavigate()
  const run = useQuotationMutation(q.id)
  const [dialog, setDialog] = useState<Dialog | null>(null)
  const approvals = useQuery({
    queryKey: ['quotation-approvals', q.id],
    queryFn: () => api.get<ApprovalInfo[]>(`/quotations/${q.id}/approvals`),
    enabled: q.status === 'PENDING_APPROVAL',
  })
  const pending = approvals.data?.find((x) => x.status === 'PENDING')
  const setStatus = (status: QuotationStatus, comment?: string) =>
    run(() => api.post<Quotation>(`/quotations/${q.id}/status`, { status, comment }), `Marked as ${status.toLowerCase()}`)

  const more = [
    a.canRecordOutcome && q.status === 'SENT' && { key: 'viewed', label: 'Mark as viewed by customer', onClick: () => setStatus('VIEWED') },
    a.canRecordOutcome && { key: 'accepted', label: 'Customer accepted', onClick: () => setDialog({ kind: 'outcome', status: 'ACCEPTED' }) },
    a.canRecordOutcome && { key: 'rejected', label: 'Customer rejected', onClick: () => setDialog({ kind: 'outcome', status: 'REJECTED' }) },
    a.canCancel && { key: 'cancel', label: 'Cancel quotation', danger: true, onClick: () => setDialog({ kind: 'cancel' }) },
  ].filter(Boolean) as { key: string; label: string; danger?: boolean; onClick: () => void }[]

  return (
    <>
      {a.canSubmit && <Button icon={<SafetyCertificateOutlined />} onClick={() => setDialog({ kind: 'submit' })}>Submit for approval</Button>}
      {q.status === 'PENDING_APPROVAL' && pending && !pending.canDecide && a.canCancel && (
        <Popconfirm title="Withdraw the approval request?" onConfirm={() => run(() => api.post<Quotation>(`/quotations/${q.id}/withdraw`), 'Approval request withdrawn')}>
          <Button>Withdraw request</Button>
        </Popconfirm>
      )}
      {a.canApprove && pending && pending.canDecide && (
        <>
          <Button type="primary" icon={<CheckOutlined />} onClick={() => setDialog({ kind: 'approve', approvalId: pending.id })}>Approve</Button>
          <Button danger icon={<CloseOutlined />} onClick={() => setDialog({ kind: 'reject-approval', approvalId: pending.id })}>Reject</Button>
        </>
      )}
      {a.canIssue && (
        <Popconfirm
          title="Issue this quotation?"
          description="The version is frozen and its PDF is generated. Further changes need a revision."
          onConfirm={() => run(() => api.post<Quotation>(`/quotations/${q.id}/issue`), 'Quotation issued')}
        >
          <Button type="primary">Issue quotation</Button>
        </Popconfirm>
      )}
      {a.canMarkSent && <Button icon={<SendOutlined />} onClick={() => setStatus('SENT')}>Mark as sent</Button>}
      {a.canRevise && <Button icon={<CopyOutlined />} onClick={() => setDialog({ kind: 'revise' })}>Revise</Button>}
      {more.length > 0 && (
        <Dropdown menu={{ items: more.map(({ key, label, danger }) => ({ key, label, danger })), onClick: ({ key }) => more.find((m) => m.key === key)?.onClick() }}>
          <Button>More <DownOutlined /></Button>
        </Dropdown>
      )}

      {dialog?.kind === 'submit' && (
        <SubmitDialog onCancel={() => setDialog(null)} creatorId={q.createdBy.id}
          onSubmit={async (body) => { if (await run(() => api.post<Quotation>(`/quotations/${q.id}/submit`, body), 'Submitted for approval')) setDialog(null) }} />
      )}
      {dialog?.kind === 'approve' && (
        <TextDialog title="Approve quotation" label="Comment (optional)" okText="Approve" onCancel={() => setDialog(null)}
          onSubmit={async (comment) => { if (await run(() => api.post<Quotation>(`/approvals/${dialog.approvalId}/approve`, { comment }), 'Quotation approved')) setDialog(null) }} />
      )}
      {dialog?.kind === 'reject-approval' && (
        <TextDialog title="Reject and return to draft" label="Reason" required okText="Reject" danger onCancel={() => setDialog(null)}
          onSubmit={async (reason) => { if (await run(() => api.post<Quotation>(`/approvals/${dialog.approvalId}/reject`, { reason }), 'Returned to draft')) setDialog(null) }} />
      )}
      {dialog?.kind === 'outcome' && (
        <TextDialog title={dialog.status === 'ACCEPTED' ? 'Customer accepted' : 'Customer rejected'} label={dialog.status === 'ACCEPTED' ? 'Comment (e.g. PO number)' : 'Reason'}
          required={dialog.status === 'REJECTED'} okText="Save" onCancel={() => setDialog(null)}
          onSubmit={async (comment) => { if (await setStatus(dialog.status, comment)) setDialog(null) }} />
      )}
      {dialog?.kind === 'cancel' && (
        <TextDialog title="Cancel quotation" label="Reason" required okText="Cancel quotation" danger onCancel={() => setDialog(null)}
          onSubmit={async (reason) => { if (await run(() => api.post<Quotation>(`/quotations/${q.id}/cancel`, { reason }), 'Quotation cancelled')) setDialog(null) }} />
      )}
      {dialog?.kind === 'revise' && (
        <TextDialog title={`Create revision V${q.currentVersionNo + 1}`} label="What changes? (optional)" okText="Create revision" onCancel={() => setDialog(null)}
          extra="The issued version stays unchanged; the revision starts as a copy you can edit."
          onSubmit={async (comment) => {
            const next = await run(() => api.post<Quotation>(`/quotations/${q.id}/revise`, { comment }), 'Revision created')
            if (next) {
              setDialog(null)
              navigate(`/quotations/${q.id}/edit`)
            }
          }} />
      )}
    </>
  )
}

function SubmitDialog({ creatorId, onCancel, onSubmit }: { creatorId: number; onCancel: () => void; onSubmit: (body: { approverId?: number; comment?: string }) => Promise<void> }) {
  const approvers = useQuery({ queryKey: ['approvers'], queryFn: () => api.get<UserSummary[]>('/users/approvers') })
  const [approverId, setApproverId] = useState<number>()
  const [comment, setComment] = useState('')
  const [saving, setSaving] = useState(false)
  const options = (approvers.data ?? []).filter((u) => u.id !== creatorId)
  return (
    <Modal open title="Submit for approval" okText="Submit" confirmLoading={saving} onCancel={onCancel}
      onOk={async () => { setSaving(true); await onSubmit({ approverId, comment: comment.trim() || undefined }); setSaving(false) }}>
      <Form layout="vertical">
        <Form.Item label="Approver" extra="Leave empty to notify every approver">
          <Select allowClear loading={approvers.isLoading} value={approverId} onChange={setApproverId}
            options={options.map((u) => ({ value: u.id, label: `${u.fullName} · ${u.email}` }))}
            notFoundContent={approvers.isLoading ? 'Loading…' : 'No other approvers in your company'} />
        </Form.Item>
        <Form.Item label="Comment"><Input.TextArea rows={3} value={comment} onChange={(e) => setComment(e.target.value)} maxLength={2000} /></Form.Item>
      </Form>
    </Modal>
  )
}

export function TextDialog({ title, label, required, okText, danger, extra, onCancel, onSubmit }: {
  title: string; label: string; required?: boolean; okText: string; danger?: boolean; extra?: string
  onCancel: () => void; onSubmit: (text: string | undefined) => Promise<void>
}) {
  const [text, setText] = useState('')
  const [saving, setSaving] = useState(false)
  return (
    <Modal open title={title} okText={okText} okButtonProps={{ danger, disabled: required && !text.trim() }} confirmLoading={saving} onCancel={onCancel}
      onOk={async () => { setSaving(true); await onSubmit(text.trim() || undefined); setSaving(false) }}>
      <Space orientation="vertical" style={{ width: '100%' }}>
        {extra && <span className="muted">{extra}</span>}
        <Form layout="vertical">
          <Form.Item label={label} required={required}><Input.TextArea rows={3} value={text} onChange={(e) => setText(e.target.value)} maxLength={2000} autoFocus /></Form.Item>
        </Form>
      </Space>
    </Modal>
  )
}
