import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Col, Descriptions, Empty, Form, Image, Input, List, Modal, Popconfirm, Row, Select, Space, Table, Tag, Tooltip, Upload } from 'antd'
import { ArrowLeftOutlined, ArrowRightOutlined, CopyOutlined, DeleteOutlined, EditOutlined, FilePdfOutlined, StarFilled, StarOutlined, UploadOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import type { Machine, MachineDocumentType } from '../../api/types'
import { Can, useAuth } from '../../auth/AuthContext'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { formatBytes, formatDateTime, formatMoney } from '../../utils/format'

const DOC_TYPES: { value: MachineDocumentType; label: string }[] = [
  { value: 'BROCHURE', label: 'Brochure' },
  { value: 'SPECIFICATION_SHEET', label: 'Specification sheet' },
  { value: 'MANUAL', label: 'Manual' },
  { value: 'OTHER', label: 'Other' },
]

export function MachineDetailsPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { message } = App.useApp()
  const { can } = useAuth()
  const queryClient = useQueryClient()
  const machine = useQuery({ queryKey: ['machine', id], queryFn: () => api.get<Machine>(`/machines/${id}`) })
  const [uploading, setUploading] = useState(false)
  const [docModal, setDocModal] = useState(false)

  if (machine.isLoading) return <Loading />
  if (machine.isError) return <ErrorState error={machine.error} onRetry={() => machine.refetch()} />
  const m = machine.data!
  const editable = can('UPDATE_MACHINES')

  const update = (next: Machine) => {
    queryClient.setQueryData(['machine', id], next)
    queryClient.invalidateQueries({ queryKey: ['machines'] })
  }
  const run = async (fn: () => Promise<Machine | void>, success: string) => {
    try {
      const r = await fn()
      if (r) update(r)
      message.success(success)
      return r
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    }
  }
  const uploadImages = async (files: File[]) => {
    setUploading(true)
    const form = new FormData()
    files.forEach((f) => form.append('file', f))
    await run(() => api.upload<Machine>(`/machines/${m.id}/images`, form), files.length > 1 ? 'Images uploaded' : 'Image uploaded')
    setUploading(false)
  }
  const moveImage = (index: number, delta: number) => {
    const ids = m.images.map((i) => i.id)
    const [x] = ids.splice(index, 1)
    ids.splice(index + delta, 0, x)
    return run(() => api.put<Machine>(`/machines/${m.id}/images/order`, { imageIds: ids }), 'Order saved')
  }

  return (
    <>
      <PageHeader
        title={<>{m.name} <StatusTag status={m.status} /></>}
        subtitle={[m.machineCode, m.category.name, m.brand, m.modelNumber].filter(Boolean).join(' · ')}
        actions={
          <>
            <Can perm="UPDATE_MACHINES"><Button icon={<EditOutlined />} onClick={() => navigate(`/machines/${m.id}/edit`)}>Edit</Button></Can>
            <Can perm="CREATE_MACHINES">
              <Button icon={<CopyOutlined />} onClick={async () => {
                const copy = await run(() => api.post<Machine>(`/machines/${m.id}/duplicate`), 'Copy created (inactive)')
                if (copy) navigate(`/machines/${copy.id}/edit`)
              }}>Duplicate</Button>
            </Can>
            <Can perm="UPDATE_MACHINES">
              <Popconfirm title={m.status === 'ACTIVE' ? 'Deactivate this machine? It can no longer be added to new quotations.' : 'Activate this machine?'}
                onConfirm={() => run(() => api.post<Machine>(`/machines/${m.id}/${m.status === 'ACTIVE' ? 'deactivate' : 'activate'}`), 'Status updated')}>
                <Button danger={m.status === 'ACTIVE'}>{m.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</Button>
              </Popconfirm>
            </Can>
            <Can perm="DELETE_UNUSED_MACHINES">
              <Popconfirm title="Delete this machine permanently?" description="Only machines never used in a quotation can be deleted."
                onConfirm={async () => {
                  try {
                    await api.delete(`/machines/${m.id}`)
                    message.success('Machine deleted')
                    queryClient.invalidateQueries({ queryKey: ['machines'] })
                    navigate('/machines')
                  } catch (e) {
                    message.error(e instanceof Error ? e.message : 'Request failed')
                  }
                }}>
                <Button danger icon={<DeleteOutlined />}>Delete</Button>
              </Popconfirm>
            </Can>
          </>
        }
      />
      <Row gutter={[16, 16]}>
        <Col xs={24} xl={14}>
          <Card title="Details" style={{ marginBottom: 16 }}>
            <Descriptions column={{ xs: 1, md: 2 }} size="small">
              <Descriptions.Item label="Standard price">{formatMoney(m.standardPrice, m.currency)} ({m.pricingType === 'TAX_INCLUSIVE' ? 'inclusive of GST' : 'exclusive of GST'})</Descriptions.Item>
              <Descriptions.Item label="GST">{m.gstClassification === 'TAXABLE' || m.gstClassification === 'ZERO_RATED' ? `${Number(m.gstRate)}%` : m.gstClassification.replace('_', ' ').toLowerCase()}</Descriptions.Item>
              <Descriptions.Item label="HSN code">{m.hsnCode}</Descriptions.Item>
              <Descriptions.Item label="Unit">{m.unit}</Descriptions.Item>
              <Descriptions.Item label="Manufacturer">{m.manufacturer}</Descriptions.Item>
              <Descriptions.Item label="Warranty">{m.warrantyPeriod != null && m.warrantyUnit ? `${m.warrantyPeriod} ${m.warrantyUnit.toLowerCase()}` : ''}</Descriptions.Item>
              <Descriptions.Item label="Updated">{formatDateTime(m.updatedAt)}</Descriptions.Item>
            </Descriptions>
            {m.description && <p style={{ whiteSpace: 'pre-wrap', marginTop: 12 }}>{m.description}</p>}
          </Card>
          <Card title="Specifications" style={{ marginBottom: 16 }}>
            {m.specifications.length === 0 ? <Empty description="No specifications recorded" /> : (
              <Table size="small" rowKey="fieldId" pagination={false} dataSource={m.specifications}
                columns={[
                  { title: 'Specification', dataIndex: 'label', render: (v, r) => <>{v} {!r.active && <Tag>Inactive field</Tag>}{!r.showInPdf && <Tag>Hidden in PDF</Tag>}</> },
                  { title: 'Value', dataIndex: 'displayValue' },
                ]} />
            )}
          </Card>
          <Card title="Default terms">
            <Descriptions column={1} size="small">
              <Descriptions.Item label="Payment">{m.defaultPaymentTerms ?? <span className="muted">Company default</span>}</Descriptions.Item>
              <Descriptions.Item label="Delivery">{m.defaultDeliveryTerms ?? <span className="muted">Company default</span>}</Descriptions.Item>
            </Descriptions>
          </Card>
        </Col>
        <Col xs={24} xl={10}>
          <Card
            title={`Images (${m.images.length})`}
            style={{ marginBottom: 16 }}
            extra={editable && (
              <Upload multiple accept="image/jpeg,image/png,image/webp" showUploadList={false}
                beforeUpload={(file, list) => { if (file === list[list.length - 1]) uploadImages(list as File[]); return false }}>
                <Button icon={<UploadOutlined />} loading={uploading}>Upload</Button>
              </Upload>
            )}
          >
            {m.images.length === 0 ? <Empty description="No images. JPG, PNG or WebP up to 10 MB." /> : (
              <Image.PreviewGroup>
                <Row gutter={[8, 8]}>
                  {m.images.map((img, i) => (
                    <Col span={12} key={img.id}>
                      <Card size="small" styles={{ body: { padding: 6 } }}
                        cover={<Image src={img.url} alt={img.caption ?? m.name} height={130} style={{ objectFit: 'cover' }} />}
                        actions={editable ? [
                          <Tooltip key="p" title={img.primary ? 'Primary image' : 'Make primary'}>
                            <Button type="text" size="small" icon={img.primary ? <StarFilled style={{ color: '#faad14' }} /> : <StarOutlined />} disabled={img.primary}
                              onClick={() => run(() => api.post<Machine>(`/machines/${m.id}/images/${img.id}/primary`), 'Primary image set')} aria-label="Make primary" />
                          </Tooltip>,
                          <Button key="l" type="text" size="small" icon={<ArrowLeftOutlined />} disabled={i === 0} onClick={() => moveImage(i, -1)} aria-label="Move left" />,
                          <Button key="r" type="text" size="small" icon={<ArrowRightOutlined />} disabled={i === m.images.length - 1} onClick={() => moveImage(i, 1)} aria-label="Move right" />,
                          <Popconfirm key="d" title="Remove this image?" onConfirm={() => run(() => api.delete<Machine>(`/machines/${m.id}/images/${img.id}`), 'Image removed')}>
                            <Button type="text" size="small" danger icon={<DeleteOutlined />} aria-label="Remove image" />
                          </Popconfirm>,
                        ] : undefined}
                      />
                    </Col>
                  ))}
                </Row>
              </Image.PreviewGroup>
            )}
          </Card>
          <Card title="Brochures & documents" style={{ marginBottom: 16 }}
            extra={editable && <Button icon={<UploadOutlined />} onClick={() => setDocModal(true)}>Upload PDF</Button>}>
            <List
              dataSource={m.documents}
              locale={{ emptyText: 'No documents' }}
              renderItem={(d) => (
                <List.Item actions={[
                  d.url && <a key="o" href={d.url} target="_blank" rel="noreferrer">Open</a>,
                  editable && <Popconfirm key="d" title="Remove this document?" onConfirm={() => run(() => api.delete<Machine>(`/machines/${m.id}/documents/${d.id}`), 'Document removed')}><a>Remove</a></Popconfirm>,
                ].filter(Boolean)}>
                  <List.Item.Meta avatar={<FilePdfOutlined style={{ fontSize: 22, color: '#cf1322' }} />} title={d.title}
                    description={`${DOC_TYPES.find((t) => t.value === d.documentType)?.label} · ${formatBytes(d.sizeBytes)}`} />
                </List.Item>
              )}
            />
          </Card>
          <Card title="Compatible accessories">
            <List
              dataSource={m.accessories}
              locale={{ emptyText: 'No accessories linked' }}
              renderItem={(a) => (
                <List.Item onClick={() => navigate(`/accessories?q=${encodeURIComponent(a.accessoryCode)}`)} style={{ cursor: 'pointer' }}>
                  <List.Item.Meta title={<>{a.name} {a.status !== 'ACTIVE' && <StatusTag status={a.status} />}</>} description={a.accessoryCode} />
                  <span>{formatMoney(a.standardPrice, m.currency)}</span>
                </List.Item>
              )}
            />
          </Card>
        </Col>
      </Row>
      {docModal && <DocumentModal machineId={m.id} onClose={(next) => { setDocModal(false); if (next) { update(next); message.success('Document uploaded') } }} />}
    </>
  )
}

function DocumentModal({ machineId, onClose }: { machineId: number; onClose: (m?: Machine) => void }) {
  const [file, setFile] = useState<File | null>(null)
  const [title, setTitle] = useState('')
  const [type, setType] = useState<MachineDocumentType>('BROCHURE')
  const [error, setError] = useState<string>()
  const [saving, setSaving] = useState(false)
  const save = async () => {
    if (!file) return
    setSaving(true)
    setError(undefined)
    const form = new FormData()
    form.append('file', file)
    form.append('documentType', type)
    if (title.trim()) form.append('title', title.trim())
    try {
      onClose(await api.upload<Machine>(`/machines/${machineId}/documents`, form))
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Upload failed')
    } finally {
      setSaving(false)
    }
  }
  return (
    <Modal open title="Upload document" onCancel={() => onClose()} onOk={save} okText="Upload" confirmLoading={saving} okButtonProps={{ disabled: !file }}>
      <Form layout="vertical">
        <Form.Item label="PDF file" required validateStatus={error ? 'error' : undefined} help={error ?? 'PDF up to 25 MB'}>
          <Upload accept="application/pdf" maxCount={1} beforeUpload={(f) => { setFile(f); if (!title) setTitle(f.name.replace(/\.pdf$/i, '')); return false }} onRemove={() => setFile(null)}>
            <Button icon={<UploadOutlined />}>Choose file</Button>
          </Upload>
        </Form.Item>
        <Form.Item label="Type"><Select value={type} onChange={setType} options={DOC_TYPES} /></Form.Item>
        <Form.Item label="Title"><Input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} /></Form.Item>
      </Form>
      <Space />
    </Modal>
  )
}
