import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Avatar, Button, Card, Col, Form, Input, Modal, Popconfirm, Row, Select, Space, Table, Upload } from 'antd'
import { PictureOutlined, PlusOutlined, UploadOutlined } from '@ant-design/icons'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api, type Page } from '../../api/client'
import { GST_CLASSIFICATIONS, type Accessory, type RecordStatus, type TaxRate } from '../../api/types'
import { Can, useAuth } from '../../auth/AuthContext'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'
import { Field, applyServerErrors, clean } from '../../components/form'
import { formatMoney } from '../../utils/format'
import { moneySchema } from '../../utils/validation'

export function AccessoriesPage() {
  const [params] = useSearchParams()
  const [q, setQ] = useState(params.get('q') ?? '')
  const [status, setStatus] = useState<RecordStatus | undefined>(params.get('q') ? undefined : 'ACTIVE')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<Accessory | 'new' | null>(null)
  const { can } = useAuth()
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const list = useQuery({
    queryKey: ['accessories', q, status, page],
    queryFn: () => api.get<Page<Accessory>>('/accessories', { params: { q: q || undefined, status, page, size: 20 } }),
    placeholderData: keepPreviousData,
  })
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['accessories'] })
  const run = async (fn: () => Promise<unknown>, success: string) => {
    try {
      await fn()
      message.success(success)
      refresh()
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    }
  }

  return (
    <>
      <PageHeader title="Accessories" subtitle="Optional items that can be quoted with machines"
        actions={<Can perm="CREATE_MACHINES"><Button type="primary" icon={<PlusOutlined />} onClick={() => setEditing('new')}>Add accessory</Button></Can>} />
      <Card>
        <Space wrap style={{ marginBottom: 16 }}>
          <Input.Search placeholder="Name or code" allowClear defaultValue={q} onSearch={(v) => { setQ(v); setPage(0) }} style={{ width: 260 }} />
          <Select placeholder="Status" allowClear value={status} onChange={(v) => { setStatus(v); setPage(0) }} style={{ width: 130 }}
            options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'INACTIVE', label: 'Inactive' }]} />
        </Space>
        {list.isError ? <ErrorState error={list.error} onRetry={() => list.refetch()} /> : (
          <Table<Accessory>
            rowKey="id"
            loading={list.isFetching}
            dataSource={list.data?.content}
            scroll={{ x: 800 }}
            pagination={{ current: page + 1, pageSize: 20, total: list.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false }}
            columns={[
              { title: '', dataIndex: 'imageUrl', width: 64, render: (url) => <Avatar shape="square" size={40} src={url} icon={!url && <PictureOutlined />} /> },
              { title: 'Accessory', dataIndex: 'name', render: (v, r) => <>{v}<div className="muted">{r.accessoryCode}</div></> },
              { title: 'Price', dataIndex: 'standardPrice', align: 'right', render: (v, r) => <>{formatMoney(v, r.currency)}<div className="muted">{r.pricingType === 'TAX_INCLUSIVE' ? 'incl.' : '+'} GST {Number(r.gstRate)}%</div></> },
              { title: 'HSN', dataIndex: 'hsnCode' },
              { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
              {
                title: '',
                width: 260,
                render: (_, r) => can('UPDATE_MACHINES') && (
                  <Space>
                    <Button size="small" onClick={() => setEditing(r)}>Edit</Button>
                    <Upload accept="image/jpeg,image/png,image/webp" showUploadList={false} beforeUpload={(file) => {
                      const form = new FormData()
                      form.append('file', file)
                      run(() => api.upload(`/accessories/${r.id}/image`, form), 'Image uploaded')
                      return false
                    }}>
                      <Button size="small" icon={<UploadOutlined />}>Image</Button>
                    </Upload>
                    <Popconfirm title={r.status === 'ACTIVE' ? 'Deactivate this accessory?' : 'Activate this accessory?'}
                      onConfirm={() => run(() => api.post(`/accessories/${r.id}/${r.status === 'ACTIVE' ? 'deactivate' : 'activate'}`), 'Status updated')}>
                      <Button size="small">{r.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</Button>
                    </Popconfirm>
                  </Space>
                ),
              },
            ]}
          />
        )}
      </Card>
      {editing && <AccessoryModal accessory={editing === 'new' ? undefined : editing} onClose={(saved) => { setEditing(null); if (saved) refresh() }} />}
    </>
  )
}

const schema = z.object({
  accessoryCode: z.string().max(40).regex(/^[A-Za-z0-9/_.-]*$/, 'Letters, digits, / _ . - only').optional(),
  name: z.string().trim().min(1, 'Name is required').max(200),
  description: z.string().max(4000).optional(),
  standardPrice: moneySchema,
  currency: z.string().regex(/^[A-Z]{3}$/),
  pricingType: z.enum(['TAX_EXCLUSIVE', 'TAX_INCLUSIVE']),
  unit: z.string().max(20).optional(),
  hsnCode: z.union([z.literal(''), z.string().regex(/^[0-9]{4,8}$/, 'HSN code must be 4-8 digits')]).optional(),
  gstClassification: z.enum(['TAXABLE', 'EXEMPT', 'NIL_RATED', 'NON_GST', 'ZERO_RATED']),
  gstRate: z.string(),
})
type Values = z.infer<typeof schema>

function AccessoryModal({ accessory, onClose }: { accessory?: Accessory; onClose: (saved?: Accessory) => void }) {
  const { message } = App.useApp()
  const taxRates = useQuery({ queryKey: ['tax-rates'], queryFn: () => api.get<TaxRate[]>('/tax-rates') })
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      accessoryCode: accessory?.accessoryCode ?? '',
      name: accessory?.name ?? '',
      description: accessory?.description ?? '',
      standardPrice: accessory?.standardPrice ?? '',
      currency: accessory?.currency ?? 'INR',
      pricingType: accessory?.pricingType ?? 'TAX_EXCLUSIVE',
      unit: accessory?.unit ?? 'Nos',
      hsnCode: accessory?.hsnCode ?? '',
      gstClassification: accessory?.gstClassification ?? 'TAXABLE',
      gstRate: accessory ? Number(accessory.gstRate).toFixed(2) : '18.00',
    },
  })
  const classification = useWatch({ control: form.control, name: 'gstClassification' })
  const carriesRate = classification === 'TAXABLE' || classification === 'ZERO_RATED'
  const rates = Array.from(new Set((taxRates.data ?? []).filter((t) => t.active && t.classification === 'TAXABLE').map((t) => Number(t.rate).toFixed(2))))
  const submit = form.handleSubmit(async (v) => {
    const body = { ...clean(v), gstRate: carriesRate ? v.gstRate : '0.00', version: accessory?.version }
    try {
      const saved = accessory ? await api.put<Accessory>(`/accessories/${accessory.id}`, body) : await api.post<Accessory>('/accessories', body)
      message.success('Accessory saved')
      onClose(saved)
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
    }
  })
  return (
    <Modal open width={720} title={accessory ? 'Edit accessory' : 'Add accessory'} onCancel={() => onClose()} onOk={submit} okText="Save" confirmLoading={form.formState.isSubmitting} destroyOnHidden>
      <Form layout="vertical" onFinish={submit}>
        <Row gutter={12}>
          <Col xs={24} md={16}><Field control={form.control} name="name" label="Name" required>{(f) => <Input {...f} />}</Field></Col>
          <Col xs={24} md={8}><Field control={form.control} name="accessoryCode" label="Code" extra={accessory ? undefined : 'Leave empty to generate'}>{(f) => <Input {...f} />}</Field></Col>
          <Col span={24}><Field control={form.control} name="description" label="Description">{(f) => <Input.TextArea {...f} rows={2} />}</Field></Col>
          <Col xs={12} md={8}><Field control={form.control} name="standardPrice" label="Standard price" required>{(f) => <Input {...f} inputMode="decimal" />}</Field></Col>
          <Col xs={12} md={4}><Field control={form.control} name="currency" label="Currency">{(f) => <Select {...f} options={['INR', 'USD', 'EUR', 'GBP', 'AED', 'CNY', 'JPY'].map((c) => ({ value: c, label: c }))} />}</Field></Col>
          <Col xs={12} md={8}><Field control={form.control} name="pricingType" label="Price is">{(f) => <Select {...f} options={[{ value: 'TAX_EXCLUSIVE', label: 'Exclusive of GST' }, { value: 'TAX_INCLUSIVE', label: 'Inclusive of GST' }]} />}</Field></Col>
          <Col xs={12} md={4}><Field control={form.control} name="unit" label="Unit">{(f) => <Input {...f} />}</Field></Col>
          <Col xs={12} md={8}><Field control={form.control} name="gstClassification" label="GST treatment">{(f) => <Select {...f} options={GST_CLASSIFICATIONS} />}</Field></Col>
          <Col xs={12} md={8}><Field control={form.control} name="gstRate" label="GST rate">{(f) => <Select {...f} disabled={!carriesRate} options={(carriesRate ? rates : ['0.00']).map((r) => ({ value: r, label: `${Number(r)}%` }))} />}</Field></Col>
          <Col xs={12} md={8}><Field control={form.control} name="hsnCode" label="HSN code">{(f) => <Input {...f} maxLength={8} />}</Field></Col>
        </Row>
      </Form>
    </Modal>
  )
}

export function TaxRatesPanel() {
  const { can } = useAuth()
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const rates = useQuery({ queryKey: ['tax-rates'], queryFn: () => api.get<TaxRate[]>('/tax-rates') })
  const [editing, setEditing] = useState<TaxRate | 'new' | null>(null)
  const [v, setV] = useState({ name: '', rate: '18', classification: 'TAXABLE', description: '', active: true })
  const [saving, setSaving] = useState(false)
  const open = (t: TaxRate | 'new') => {
    setEditing(t)
    setV(t === 'new' ? { name: '', rate: '18', classification: 'TAXABLE', description: '', active: true } : { name: t.name, rate: String(Number(t.rate)), classification: t.classification, description: t.description ?? '', active: t.active })
  }
  const save = async () => {
    setSaving(true)
    try {
      const body = { ...v, description: v.description || undefined }
      if (editing === 'new') await api.post('/tax-rates', body)
      else if (editing) await api.put(`/tax-rates/${editing.id}`, body)
      queryClient.invalidateQueries({ queryKey: ['tax-rates'] })
      message.success('Tax rate saved')
      setEditing(null)
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    } finally {
      setSaving(false)
    }
  }
  const manage = can('MANAGE_SETTINGS')
  return (
    <Card title="GST rates" extra={manage && <Button icon={<PlusOutlined />} onClick={() => open('new')}>Add rate</Button>}>
      {rates.isError ? <ErrorState error={rates.error} /> : (
        <Table<TaxRate> rowKey="id" size="small" loading={rates.isLoading} dataSource={rates.data} pagination={false}
          columns={[
            { title: 'Name', dataIndex: 'name' },
            { title: 'Rate', dataIndex: 'rate', render: (r) => `${Number(r)}%` },
            { title: 'Treatment', dataIndex: 'classification', render: (c) => GST_CLASSIFICATIONS.find((g) => g.value === c)?.label },
            { title: 'Status', dataIndex: 'active', render: (a) => <StatusTag status={a ? 'ACTIVE' : 'INACTIVE'} /> },
            { title: '', width: 80, render: (_, r) => manage && <Button size="small" onClick={() => open(r)}>Edit</Button> },
          ]} />
      )}
      {editing && (
        <Modal open title={editing === 'new' ? 'Add GST rate' : 'Edit GST rate'} onCancel={() => setEditing(null)} onOk={save} okText="Save" confirmLoading={saving}
          okButtonProps={{ disabled: !v.name.trim() || !/^\d{1,3}(\.\d{1,2})?$/.test(v.rate) }}>
          <Form layout="vertical">
            <Form.Item label="Name" required><Input value={v.name} onChange={(e) => setV({ ...v, name: e.target.value })} /></Form.Item>
            <Row gutter={12}>
              <Col span={12}><Form.Item label="Treatment"><Select value={v.classification} onChange={(c) => setV({ ...v, classification: c })} options={GST_CLASSIFICATIONS} /></Form.Item></Col>
              <Col span={12}><Form.Item label="Rate (%)"><Input value={v.rate} inputMode="decimal" disabled={v.classification !== 'TAXABLE' && v.classification !== 'ZERO_RATED'} onChange={(e) => setV({ ...v, rate: e.target.value })} /></Form.Item></Col>
            </Row>
            <Form.Item label="Description"><Input value={v.description} onChange={(e) => setV({ ...v, description: e.target.value })} /></Form.Item>
            <Select value={v.active ? 'yes' : 'no'} onChange={(a) => setV({ ...v, active: a === 'yes' })} options={[{ value: 'yes', label: 'Active' }, { value: 'no', label: 'Inactive' }]} style={{ width: 140 }} />
          </Form>
        </Modal>
      )}
    </Card>
  )
}
