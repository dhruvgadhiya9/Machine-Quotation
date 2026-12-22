import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { Button, Card, Col, Row, Segmented, Space, Tag, Timeline } from 'antd'
import { EditOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import type { HistoryEntry, Quotation, QuotationVersion } from '../../api/types'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { formatDate, formatDateTime, formatMoney } from '../../utils/format'
import { QuotationView } from './QuotationView'
import { QuotationActionsBar } from './QuotationActions'
import { DocumentsCard, PreviewButton } from './QuotationDocuments'

export function QuotationDetailsPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const quotation = useQuery({ queryKey: ['quotation', id], queryFn: () => api.get<Quotation>(`/quotations/${id}`) })
  const history = useQuery({ queryKey: ['quotation-history', id], queryFn: () => api.get<HistoryEntry[]>(`/quotations/${id}/history`) })
  const [versionNo, setVersionNo] = useState<number | null>(null)
  const q = quotation.data
  const selected = versionNo ?? q?.currentVersionNo
  const version = useQuery({
    queryKey: ['quotation-version', id, selected],
    queryFn: () => api.get<QuotationVersion>(`/quotations/${id}/versions/${selected}`),
    enabled: !!q && selected !== q.currentVersionNo,
  })

  if (quotation.isLoading) return <Loading />
  if (quotation.isError) return <ErrorState error={quotation.error} onRetry={() => quotation.refetch()} />
  const data = q!
  const shown = selected === data.currentVersionNo ? data.current : version.data

  return (
    <>
      <PageHeader
        title={<Space wrap>{data.quotationNumber}<StatusTag status={data.status} />{data.currentVersionNo > 1 && <Tag>V{data.currentVersionNo}</Tag>}</Space>}
        subtitle={`${data.customer.name} · ${formatDate(data.quotationDate)} · ${formatMoney(data.grandTotal, data.currency)} · by ${data.createdBy.name}`}
        actions={
          <>
            {data.actions.canEdit && <Button type="primary" icon={<EditOutlined />} onClick={() => navigate(`/quotations/${data.id}/edit`)}>Edit draft</Button>}
            <PreviewButton quotation={data} />
            <QuotationActionsBar quotation={data} />
          </>
        }
      />
      <Row gutter={[16, 16]}>
        <Col xs={24} xl={18}>
          {data.versions.length > 1 && (
            <Segmented
              style={{ marginBottom: 12 }}
              value={selected}
              onChange={(v) => setVersionNo(Number(v))}
              options={[...data.versions].sort((a, b) => a.versionNo - b.versionNo).map((v) => ({ value: v.versionNo, label: `V${v.versionNo}${v.locked ? '' : ' (draft)'}` }))}
            />
          )}
          {shown ? <QuotationView version={shown} showInternal /> : version.isError ? <ErrorState error={version.error} /> : <Loading />}
        </Col>
        <Col xs={24} xl={6}>
          {data.versions.some((v) => v.locked) && <DocumentsCard quotation={data} />}
          <Card size="small" title="History">
            {history.isError ? <ErrorState error={history.error} /> : (
              <Timeline
                items={(history.data ?? []).map((h) => ({
                  content: (
                    <>
                      <div><StatusTag status={h.toStatus} /> <span className="muted">V{h.versionNo}</span></div>
                      <div className="muted" style={{ fontSize: 12 }}>{formatDateTime(h.at)}{h.changedBy && ` · ${h.changedBy.name}`}</div>
                      {h.comment && <div style={{ fontSize: 12, whiteSpace: 'pre-wrap' }}>{h.comment}</div>}
                    </>
                  ),
                }))}
              />
            )}
          </Card>
        </Col>
      </Row>
    </>
  )
}
