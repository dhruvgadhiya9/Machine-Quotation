import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Empty, Input, InputNumber, List, Modal, Popconfirm, Space, Tag, Typography } from 'antd'
import { DownloadOutlined, EyeOutlined, LinkOutlined } from '@ant-design/icons'
import { ApiError, api } from '../../api/client'
import type { Quotation } from '../../api/types'
import { formatDateTime } from '../../utils/format'

export interface QuotationDocumentInfo {
  id: number
  versionNo: number
  templateCode: string
  sha256: string
  createdAt: string
  shared: boolean
  shareExpiresAt?: string
}

interface ShareResult {
  url: string
  expiresAt: string
  versionNo: number
}

/** Errors of blob requests arrive as a JSON blob; turn them into a readable message. */
async function fetchPdf(url: string): Promise<Blob> {
  try {
    return await api.blob(url)
  } catch (e) {
    const err = e as { response?: { data?: unknown; status?: number } } & Error
    const data = err.response?.data
    if (data instanceof Blob) {
      try {
        const body = JSON.parse(await data.text()) as { message?: string }
        throw new ApiError(err.response?.status ?? 0, body.message ?? 'Request failed', [])
      } catch (inner) {
        if (inner instanceof ApiError) throw inner
      }
    }
    throw e
  }
}

export function usePdfActions() {
  const { message } = App.useApp()
  const open = async (url: string) => {
    // open the tab synchronously so pop-up blockers allow it, then load the PDF into it
    const tab = window.open('', '_blank')
    try {
      const blob = await fetchPdf(url)
      const objectUrl = URL.createObjectURL(blob)
      if (tab) tab.location.href = objectUrl
      else window.location.href = objectUrl
      setTimeout(() => URL.revokeObjectURL(objectUrl), 60_000)
    } catch (e) {
      tab?.close()
      message.error(e instanceof Error ? e.message : 'Could not open the PDF')
    }
  }
  const download = async (url: string, fileName: string) => {
    try {
      const blob = await fetchPdf(url)
      const objectUrl = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = objectUrl
      a.download = fileName
      document.body.appendChild(a)
      a.click()
      a.remove()
      setTimeout(() => URL.revokeObjectURL(objectUrl), 10_000)
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Download failed')
    }
  }
  return { open, download }
}

export function PreviewButton({ quotation }: { quotation: Quotation }) {
  const { open } = usePdfActions()
  const issued = quotation.current.locked
  if (quotation.current.items.length === 0) return null
  return (
    <Button icon={<EyeOutlined />} onClick={() => open(`/quotations/${quotation.id}/preview`)}>
      {issued ? 'View PDF' : 'Preview PDF'}
    </Button>
  )
}

export function DocumentsCard({ quotation }: { quotation: Quotation }) {
  const q = quotation
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const { open, download } = usePdfActions()
  const [shareFor, setShareFor] = useState<number | null>(null)
  const [days, setDays] = useState<number>(7)
  const [link, setLink] = useState<ShareResult | null>(null)
  const [busy, setBusy] = useState(false)
  const docs = useQuery({
    queryKey: ['quotation-documents', q.id],
    queryFn: () => api.get<QuotationDocumentInfo[]>(`/quotations/${q.id}/documents`),
  })
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['quotation-documents', q.id] })
  const canShare = q.actions.canDownload && q.status !== 'CANCELLED'

  const createLink = async () => {
    if (shareFor == null) return
    setBusy(true)
    try {
      setLink(await api.post<ShareResult>(`/quotations/${q.id}/share`, { versionNo: shareFor, days }))
      refresh()
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Could not create the link')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Card size="small" title="Issued documents" style={{ marginBottom: 16 }}
      extra={docs.data?.some((d) => d.shared) && q.actions.canDownload && (
        <Popconfirm title="Disable all share links of this quotation?" onConfirm={async () => {
          try { await api.delete(`/quotations/${q.id}/share`); message.success('Share links disabled'); refresh() }
          catch (e) { message.error(e instanceof Error ? e.message : 'Request failed') }
        }}>
          <Button size="small" type="link" danger>Revoke links</Button>
        </Popconfirm>
      )}>
      {docs.data && docs.data.length === 0 ? (
        <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="A PDF is generated when the quotation is issued" />
      ) : (
        <List
          loading={docs.isLoading}
          dataSource={docs.data ?? []}
          renderItem={(d) => (
            <List.Item>
              <div style={{ width: '100%' }}>
                <Space wrap>
                  <b>V{d.versionNo}</b>
                  <span className="muted" style={{ fontSize: 12 }}>{formatDateTime(d.createdAt)}</span>
                  {d.shared && <Tag color="blue">Shared until {formatDateTime(d.shareExpiresAt)}</Tag>}
                </Space>
                <div className="muted" style={{ fontSize: 11 }} title={d.sha256}>SHA-256 {d.sha256.slice(0, 16)}…</div>
                {q.actions.canDownload && (
                  <Space size={4} style={{ marginTop: 4 }}>
                    <Button size="small" icon={<EyeOutlined />} onClick={() => open(`/quotations/${q.id}/pdf?version=${d.versionNo}&inline=true`)} />
                    <Button size="small" icon={<DownloadOutlined />} onClick={() => download(`/quotations/${q.id}/pdf?version=${d.versionNo}`, `${q.quotationNumber}-V${d.versionNo}.pdf`)}>Download</Button>
                    {canShare && <Button size="small" icon={<LinkOutlined />} onClick={() => { setShareFor(d.versionNo); setLink(null) }}>Share</Button>}
                  </Space>
                )}
              </div>
            </List.Item>
          )}
        />
      )}
      {shareFor != null && (
        <Modal open title={`Share ${q.quotationNumber} V${shareFor}`} onCancel={() => setShareFor(null)}
          footer={link ? <Button onClick={() => setShareFor(null)}>Close</Button> : undefined}
          okText="Create link" confirmLoading={busy} onOk={createLink}>
          {link ? (
            <Space orientation="vertical" style={{ width: '100%' }}>
              <span>Anyone with this link can open the PDF until {formatDateTime(link.expiresAt)}. Creating a new link disables this one.</span>
              <Space.Compact style={{ width: '100%' }}>
                <Input readOnly value={link.url} />
                <Button onClick={async () => { await navigator.clipboard.writeText(link.url); message.success('Link copied') }}>Copy</Button>
              </Space.Compact>
              <Typography.Text type="secondary" style={{ fontSize: 12 }}>When a sent quotation is opened through the link, its status changes to Viewed.</Typography.Text>
            </Space>
          ) : (
            <Space>
              Link valid for <InputNumber min={1} max={30} value={days} onChange={(v) => setDays(v ?? 7)} /> days
            </Space>
          )}
        </Modal>
      )}
    </Card>
  )
}
