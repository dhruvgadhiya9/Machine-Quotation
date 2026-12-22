import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Checkbox, Col, Form, Input, InputNumber, List, Modal, Popconfirm, Row, Select, Space, Table, Tag, Tooltip } from 'antd'
import { ArrowDownOutlined, ArrowUpOutlined, EditOutlined, PlusOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import { SPEC_FIELD_TYPES, type MachineCategory, type SpecFieldType, type SpecificationField } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'

export function CategoriesPage() {
  const { can } = useAuth()
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const categories = useQuery({ queryKey: ['categories', 'all'], queryFn: () => api.get<MachineCategory[]>('/machine-categories') })
  const [selected, setSelected] = useState<number | null>(null)
  const [editing, setEditing] = useState<MachineCategory | 'new' | null>(null)
  const current = categories.data?.find((c) => c.id === selected) ?? categories.data?.[0]

  const refresh = () => queryClient.invalidateQueries({ queryKey: ['categories'] })
  const toggle = async (c: MachineCategory) => {
    try {
      await api.post(`/machine-categories/${c.id}/${c.status === 'ACTIVE' ? 'deactivate' : 'activate'}`)
      message.success('Category updated')
      refresh()
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    }
  }

  if (categories.isError) return <ErrorState error={categories.error} onRetry={() => categories.refetch()} />
  return (
    <>
      <PageHeader
        title="Machine categories"
        subtitle="Categories and the specification fields machines in them must fill in"
        actions={can('CREATE_MACHINES') && <Button type="primary" icon={<PlusOutlined />} onClick={() => setEditing('new')}>Add category</Button>}
      />
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={10}>
          <Card>
            <Table<MachineCategory>
              rowKey="id"
              size="small"
              loading={categories.isLoading}
              dataSource={categories.data}
              pagination={false}
              rowClassName={(r) => (r.id === current?.id ? 'ant-table-row-selected' : '')}
              onRow={(r) => ({ onClick: () => setSelected(r.id), style: { cursor: 'pointer' } })}
              columns={[
                { title: 'Name', dataIndex: 'name', render: (v, r) => <>{v}<div className="muted">{r.code}</div></> },
                { title: 'Status', dataIndex: 'status', width: 100, render: (s) => <StatusTag status={s} /> },
                {
                  title: '',
                  width: 150,
                  render: (_, r) => can('UPDATE_MACHINES') && (
                    <Space onClick={(e) => e.stopPropagation()}>
                      <Button size="small" icon={<EditOutlined />} onClick={() => setEditing(r)} aria-label="Edit category" />
                      <Popconfirm title={r.status === 'ACTIVE' ? 'Deactivate this category? Its machines stay unchanged.' : 'Activate this category?'} onConfirm={() => toggle(r)}>
                        <Button size="small">{r.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</Button>
                      </Popconfirm>
                    </Space>
                  ),
                },
              ]}
            />
          </Card>
        </Col>
        <Col xs={24} lg={14}>
          {current && <FieldsPanel category={current} editable={can('UPDATE_MACHINES')} />}
        </Col>
      </Row>
      {editing && <CategoryModal category={editing === 'new' ? undefined : editing} onClose={(saved) => { setEditing(null); if (saved) { refresh(); setSelected(saved.id) } }} />}
    </>
  )
}

function CategoryModal({ category, onClose }: { category?: MachineCategory; onClose: (saved?: MachineCategory) => void }) {
  const { message } = App.useApp()
  const [values, setValues] = useState({ name: category?.name ?? '', code: category?.code ?? '', description: category?.description ?? '', displayOrder: category?.displayOrder })
  const [error, setError] = useState<string>()
  const [saving, setSaving] = useState(false)
  const save = async () => {
    setSaving(true)
    setError(undefined)
    try {
      const body = { ...values, code: values.code || undefined, description: values.description || undefined, version: category?.version }
      const saved = category ? await api.put<MachineCategory>(`/machine-categories/${category.id}`, body) : await api.post<MachineCategory>('/machine-categories', body)
      message.success('Category saved')
      onClose(saved)
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Request failed')
    } finally {
      setSaving(false)
    }
  }
  return (
    <Modal open title={category ? 'Edit category' : 'Add category'} onCancel={() => onClose()} onOk={save} okText="Save" confirmLoading={saving} okButtonProps={{ disabled: !values.name.trim() }}>
      <Form layout="vertical">
        <Form.Item label="Name" required validateStatus={error ? 'error' : undefined} help={error}>
          <Input value={values.name} onChange={(e) => setValues({ ...values, name: e.target.value })} />
        </Form.Item>
        <Form.Item label="Code" extra={category ? 'The code cannot be changed' : 'Leave empty to derive it from the name'}>
          <Input value={values.code} disabled={!!category} onChange={(e) => setValues({ ...values, code: e.target.value })} />
        </Form.Item>
        <Form.Item label="Description">
          <Input.TextArea rows={2} value={values.description} onChange={(e) => setValues({ ...values, description: e.target.value })} />
        </Form.Item>
        <Form.Item label="Display order">
          <InputNumber min={0} value={values.displayOrder} onChange={(v) => setValues({ ...values, displayOrder: v ?? undefined })} />
        </Form.Item>
      </Form>
    </Modal>
  )
}

function FieldsPanel({ category, editable }: { category: MachineCategory; editable: boolean }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const key = ['category-fields', category.id]
  const fields = useQuery({ queryKey: key, queryFn: () => api.get<SpecificationField[]>(`/machine-categories/${category.id}/fields`) })
  const [editing, setEditing] = useState<SpecificationField | 'new' | null>(null)

  const run = async (fn: () => Promise<unknown>, success?: string) => {
    try {
      const result = await fn()
      queryClient.invalidateQueries({ queryKey: key })
      const msg = (result as { message?: string } | undefined)?.message ?? success
      if (msg) message.success(msg)
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
    }
  }
  const move = (index: number, delta: number) => {
    const ids = (fields.data ?? []).map((f) => f.id)
    const [id] = ids.splice(index, 1)
    ids.splice(index + delta, 0, id)
    return run(() => api.put(`/machine-categories/${category.id}/fields/order`, { fieldIds: ids }))
  }

  return (
    <Card
      title={`Specification fields · ${category.name}`}
      extra={editable && <Button icon={<PlusOutlined />} onClick={() => setEditing('new')}>Add field</Button>}
    >
      {fields.isError ? (
        <ErrorState error={fields.error} onRetry={() => fields.refetch()} />
      ) : (
        <List
          loading={fields.isLoading}
          dataSource={fields.data}
          locale={{ emptyText: 'No specification fields. Machines in this category only have the standard details.' }}
          renderItem={(f, i) => (
            <List.Item
              actions={editable ? [
                <Tooltip key="up" title="Move up"><Button size="small" type="text" icon={<ArrowUpOutlined />} disabled={i === 0} onClick={() => move(i, -1)} aria-label="Move up" /></Tooltip>,
                <Tooltip key="down" title="Move down"><Button size="small" type="text" icon={<ArrowDownOutlined />} disabled={i === (fields.data?.length ?? 0) - 1} onClick={() => move(i, 1)} aria-label="Move down" /></Tooltip>,
                <Button key="e" size="small" onClick={() => setEditing(f)}>Edit</Button>,
                <Popconfirm key="d" title="Delete this field?" description="If machines already use it, it is deactivated instead." onConfirm={() => run(() => api.delete(`/specification-fields/${f.id}`))}>
                  <Button size="small" danger>Delete</Button>
                </Popconfirm>,
              ] : []}
            >
              <List.Item.Meta
                title={
                  <Space wrap size={4}>
                    <span>{f.label}{f.unit && <span className="muted"> ({f.unit})</span>}</span>
                    <Tag>{SPEC_FIELD_TYPES.find((t) => t.value === f.fieldType)?.label}</Tag>
                    {f.required && <Tag color="red">Required</Tag>}
                    {!f.showInPdf && <Tag>Hidden in PDF</Tag>}
                    {!f.active && <Tag color="default">Inactive</Tag>}
                  </Space>
                }
                description={<>
                  <code>{f.fieldKey}</code>
                  {f.options.length > 0 && <> · {f.options.join(', ')}</>}
                  {f.defaultValue && <> · default {f.defaultValue}</>}
                </>}
              />
            </List.Item>
          )}
        />
      )}
      {editing && (
        <FieldModal
          field={editing === 'new' ? undefined : editing}
          onCancel={() => setEditing(null)}
          onSave={async (body) => {
            await (editing === 'new' ? api.post(`/machine-categories/${category.id}/fields`, body) : api.put(`/specification-fields/${editing.id}`, body))
            queryClient.invalidateQueries({ queryKey: key })
            message.success('Field saved')
            setEditing(null)
          }}
        />
      )}
    </Card>
  )
}

function FieldModal({ field, onCancel, onSave }: { field?: SpecificationField; onCancel: () => void; onSave: (body: Record<string, unknown>) => Promise<void> }) {
  const [v, setV] = useState({
    label: field?.label ?? '',
    fieldKey: field?.fieldKey ?? '',
    fieldType: (field?.fieldType ?? 'TEXT') as SpecFieldType,
    unit: field?.unit ?? '',
    required: field?.required ?? false,
    defaultValue: field?.defaultValue ?? '',
    options: field?.options ?? [],
    showInPdf: field?.showInPdf ?? true,
    active: field?.active ?? true,
  })
  const [error, setError] = useState<string>()
  const [saving, setSaving] = useState(false)
  const set = <K extends keyof typeof v>(k: K, value: (typeof v)[K]) => setV((s) => ({ ...s, [k]: value }))
  const save = async () => {
    setSaving(true)
    setError(undefined)
    try {
      await onSave({ ...v, fieldKey: v.fieldKey || undefined, unit: v.unit || undefined, defaultValue: v.defaultValue || undefined, options: v.fieldType === 'DROPDOWN' ? v.options : undefined })
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Request failed')
    } finally {
      setSaving(false)
    }
  }
  return (
    <Modal open title={field ? 'Edit specification field' : 'Add specification field'} onCancel={onCancel} onOk={save} okText="Save" confirmLoading={saving}
      okButtonProps={{ disabled: !v.label.trim() || (v.fieldType === 'DROPDOWN' && v.options.length === 0) }}>
      <Form layout="vertical">
        {error && <Form.Item validateStatus="error" help={error} />}
        <Row gutter={12}>
          <Col span={14}><Form.Item label="Label" required><Input value={v.label} onChange={(e) => set('label', e.target.value)} /></Form.Item></Col>
          <Col span={10}>
            <Form.Item label="Key" extra={field ? 'Cannot be changed' : 'Optional, derived from the label'}>
              <Input value={v.fieldKey} disabled={!!field} onChange={(e) => set('fieldKey', e.target.value)} />
            </Form.Item>
          </Col>
          <Col span={14}><Form.Item label="Type"><Select value={v.fieldType} options={SPEC_FIELD_TYPES} onChange={(t) => set('fieldType', t)} /></Form.Item></Col>
          <Col span={10}><Form.Item label="Unit"><Input value={v.unit} placeholder="e.g. inch, RPM" disabled={v.fieldType === 'BOOLEAN'} onChange={(e) => set('unit', e.target.value)} /></Form.Item></Col>
          {v.fieldType === 'DROPDOWN' && (
            <Col span={24}>
              <Form.Item label="Options" required extra="Type an option and press Enter">
                <Select mode="tags" value={v.options} onChange={(o) => set('options', o)} open={false} />
              </Form.Item>
            </Col>
          )}
          <Col span={24}>
            <Form.Item label="Default value">
              {v.fieldType === 'BOOLEAN' ? (
                <Select allowClear value={v.defaultValue || undefined} onChange={(d) => set('defaultValue', d ?? '')} options={[{ value: 'true', label: 'Yes' }, { value: 'false', label: 'No' }]} />
              ) : v.fieldType === 'DROPDOWN' ? (
                <Select allowClear value={v.defaultValue || undefined} onChange={(d) => set('defaultValue', d ?? '')} options={v.options.map((o) => ({ value: o, label: o }))} />
              ) : (
                <Input value={v.defaultValue} onChange={(e) => set('defaultValue', e.target.value)} />
              )}
            </Form.Item>
          </Col>
        </Row>
        <Space wrap>
          <Checkbox checked={v.required} onChange={(e) => set('required', e.target.checked)}>Required</Checkbox>
          <Checkbox checked={v.showInPdf} onChange={(e) => set('showInPdf', e.target.checked)}>Show in quotation PDF</Checkbox>
          <Checkbox checked={v.active} onChange={(e) => set('active', e.target.checked)}>Active</Checkbox>
        </Space>
      </Form>
    </Modal>
  )
}
