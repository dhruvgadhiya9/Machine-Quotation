import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { App, Button, Card, Col, Divider, Form, Input, InputNumber, Row, Select, Space } from 'antd'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api, type Page } from '../../api/client'
import { GST_CLASSIFICATIONS, type Accessory, type Machine, type MachineCategory, type SpecificationField, type TaxRate } from '../../api/types'
import { Field, applyServerErrors, clean } from '../../components/form'
import { moneySchema } from '../../utils/validation'

const schema = z.object({
  machineCode: z.string().max(40).regex(/^[A-Za-z0-9/_.-]*$/, 'Letters, digits, / _ . - only').optional(),
  name: z.string().trim().min(1, 'Machine name is required').max(200),
  categoryId: z.number({ error: 'Select a category' }),
  brand: z.string().max(100).optional(),
  manufacturer: z.string().max(150).optional(),
  modelNumber: z.string().max(100).optional(),
  description: z.string().max(10000).optional(),
  standardPrice: moneySchema,
  currency: z.string().regex(/^[A-Z]{3}$/, '3-letter currency code'),
  pricingType: z.enum(['TAX_EXCLUSIVE', 'TAX_INCLUSIVE']),
  hsnCode: z.union([z.literal(''), z.string().regex(/^[0-9]{4,8}$/, 'HSN code must be 4-8 digits')]).optional(),
  gstClassification: z.enum(['TAXABLE', 'EXEMPT', 'NIL_RATED', 'NON_GST', 'ZERO_RATED']),
  gstRate: z.string().regex(/^\d{1,3}(\.\d{1,2})?$/, 'Select a GST rate'),
  unit: z.string().max(20).optional(),
  warrantyPeriod: z.number().int().min(0).max(600).nullable().optional(),
  warrantyUnit: z.enum(['MONTHS', 'YEARS']).nullable().optional(),
  defaultPaymentTerms: z.string().max(4000).optional(),
  defaultDeliveryTerms: z.string().max(4000).optional(),
  specifications: z.record(z.string(), z.string().optional()),
  accessoryIds: z.array(z.number()),
})
type Values = z.infer<typeof schema>

export function MachineForm({ machine, onSaved, onCancel }: { machine?: Machine; onSaved: (m: Machine) => void; onCancel: () => void }) {
  const { message } = App.useApp()
  const categories = useQuery({ queryKey: ['categories', 'ACTIVE'], queryFn: () => api.get<MachineCategory[]>('/machine-categories', { params: { status: 'ACTIVE' } }) })
  const taxRates = useQuery({ queryKey: ['tax-rates'], queryFn: () => api.get<TaxRate[]>('/tax-rates') })
  const accessories = useQuery({ queryKey: ['accessories', 'options'], queryFn: () => api.get<Page<Accessory>>('/accessories', { params: { status: 'ACTIVE', size: 100 } }) })

  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      machineCode: machine?.machineCode ?? '',
      name: machine?.name ?? '',
      categoryId: machine?.category.id,
      brand: machine?.brand ?? '',
      manufacturer: machine?.manufacturer ?? '',
      modelNumber: machine?.modelNumber ?? '',
      description: machine?.description ?? '',
      standardPrice: machine?.standardPrice ?? '',
      currency: machine?.currency ?? 'INR',
      pricingType: machine?.pricingType ?? 'TAX_EXCLUSIVE',
      hsnCode: machine?.hsnCode ?? '',
      gstClassification: machine?.gstClassification ?? 'TAXABLE',
      gstRate: machine ? Number(machine.gstRate).toFixed(2) : '18.00',
      unit: machine?.unit ?? 'Nos',
      warrantyPeriod: machine?.warrantyPeriod ?? null,
      warrantyUnit: machine?.warrantyUnit ?? null,
      defaultPaymentTerms: machine?.defaultPaymentTerms ?? '',
      defaultDeliveryTerms: machine?.defaultDeliveryTerms ?? '',
      specifications: Object.fromEntries((machine?.specifications ?? []).map((s) => [s.fieldKey, s.value])),
      accessoryIds: machine?.accessories.map((a) => a.id) ?? [],
    },
  })
  const categoryId = useWatch({ control: form.control, name: 'categoryId' })
  const classification = useWatch({ control: form.control, name: 'gstClassification' })
  const fields = useQuery({
    queryKey: ['category-fields', categoryId],
    queryFn: () => api.get<SpecificationField[]>(`/machine-categories/${categoryId}/fields`),
    enabled: !!categoryId,
  })
  const activeFields = (fields.data ?? []).filter((f) => f.active)

  useEffect(() => {
    if (classification !== 'TAXABLE' && classification !== 'ZERO_RATED') form.setValue('gstRate', '0.00')
  }, [classification, form])

  const submit = form.handleSubmit(async (values) => {
    const missing = activeFields.filter((f) => f.required && !f.defaultValue && !values.specifications[f.fieldKey]?.trim())
    if (missing.length) {
      missing.forEach((f) => form.setError(`specifications.${f.fieldKey}`, { message: `${f.label} is required` }))
      return
    }
    const specs = Object.fromEntries(
      activeFields.map((f) => [f.fieldKey, values.specifications[f.fieldKey]?.trim()]).filter(([, v]) => v),
    )
    const { specifications: _ignored, ...rest } = values
    const body = { ...clean(rest), specifications: specs, version: machine?.version }
    try {
      const saved = machine ? await api.put<Machine>(`/machines/${machine.id}`, body) : await api.post<Machine>('/machines', body)
      message.success(machine ? 'Machine saved' : `Machine ${saved.machineCode} created`)
      onSaved(saved)
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
    }
  })

  const categoryOptions = [
    ...(categories.data ?? []).map((c) => ({ value: c.id, label: c.name })),
    ...(machine && !categories.data?.some((c) => c.id === machine.category.id) ? [{ value: machine.category.id, label: `${machine.category.name} (inactive)` }] : []),
  ]
  const rateOptions = Array.from(new Set((taxRates.data ?? []).filter((t) => t.active && (t.classification === 'TAXABLE' || t.classification === 'ZERO_RATED')).map((t) => Number(t.rate).toFixed(2))))
    .map((r) => ({ value: r, label: `${Number(r)}%` }))

  return (
    <Form layout="vertical" onFinish={submit}>
      <Card title="Machine details" style={{ marginBottom: 16 }}>
        <Row gutter={12}>
          <Col xs={24} md={12}><Field control={form.control} name="name" label="Machine name" required>{(f) => <Input {...f} />}</Field></Col>
          <Col xs={24} md={6}><Field control={form.control} name="machineCode" label="Machine code" extra={machine ? undefined : 'Leave empty to generate'}>{(f) => <Input {...f} />}</Field></Col>
          <Col xs={24} md={6}>
            <Field control={form.control} name="categoryId" label="Category" required>
              {(f) => <Select {...f} loading={categories.isLoading} options={categoryOptions} showSearch={{ optionFilterProp: 'label' }} />}
            </Field>
          </Col>
          <Col xs={24} md={8}><Field control={form.control} name="brand" label="Brand">{(f) => <Input {...f} />}</Field></Col>
          <Col xs={24} md={8}><Field control={form.control} name="manufacturer" label="Manufacturer">{(f) => <Input {...f} />}</Field></Col>
          <Col xs={24} md={8}><Field control={form.control} name="modelNumber" label="Model number">{(f) => <Input {...f} />}</Field></Col>
          <Col span={24}><Field control={form.control} name="description" label="Description">{(f) => <Input.TextArea {...f} rows={3} />}</Field></Col>
        </Row>
      </Card>

      <Card title="Pricing & tax" style={{ marginBottom: 16 }}>
        <Row gutter={12}>
          <Col xs={24} md={6}><Field control={form.control} name="standardPrice" label="Standard price" required>{(f) => <Input {...f} inputMode="decimal" />}</Field></Col>
          <Col xs={12} md={4}><Field control={form.control} name="currency" label="Currency">{(f) => <Select {...f} options={['INR', 'USD', 'EUR', 'GBP', 'AED', 'CNY', 'JPY'].map((c) => ({ value: c, label: c }))} />}</Field></Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="pricingType" label="Price is">
              {(f) => <Select {...f} options={[{ value: 'TAX_EXCLUSIVE', label: 'Exclusive of GST' }, { value: 'TAX_INCLUSIVE', label: 'Inclusive of GST' }]} />}
            </Field>
          </Col>
          <Col xs={12} md={4}><Field control={form.control} name="unit" label="Unit">{(f) => <Input {...f} />}</Field></Col>
          <Col xs={12} md={4}><Field control={form.control} name="hsnCode" label="HSN code">{(f) => <Input {...f} maxLength={8} />}</Field></Col>
          <Col xs={12} md={6}><Field control={form.control} name="gstClassification" label="GST treatment">{(f) => <Select {...f} options={GST_CLASSIFICATIONS} />}</Field></Col>
          <Col xs={12} md={4}>
            <Field control={form.control} name="gstRate" label="GST rate">
              {(f) => <Select {...f} disabled={classification !== 'TAXABLE' && classification !== 'ZERO_RATED'} options={classification === 'TAXABLE' || classification === 'ZERO_RATED' ? rateOptions : [{ value: '0.00', label: '0%' }]} />}
            </Field>
          </Col>
          <Col xs={12} md={4}>
            <Field control={form.control} name="warrantyPeriod" label="Warranty">
              {(f) => <InputNumber {...f} min={0} max={600} style={{ width: '100%' }} />}
            </Field>
          </Col>
          <Col xs={12} md={4}>
            <Field control={form.control} name="warrantyUnit" label="Warranty unit">
              {(f) => <Select {...f} allowClear options={[{ value: 'MONTHS', label: 'Months' }, { value: 'YEARS', label: 'Years' }]} />}
            </Field>
          </Col>
        </Row>
      </Card>

      <Card title="Specifications" style={{ marginBottom: 16 }}>
        {!categoryId ? (
          <span className="muted">Select a category to see its specification fields.</span>
        ) : activeFields.length === 0 ? (
          <span className="muted">{fields.isLoading ? 'Loading fields…' : 'This category has no specification fields.'}</span>
        ) : (
          <Row gutter={12}>
            {activeFields.map((f) => (
              <Col key={f.fieldKey} xs={24} md={f.fieldType === 'TEXTAREA' ? 24 : 8}>
                <Controller
                  control={form.control}
                  name={`specifications.${f.fieldKey}`}
                  render={({ field, fieldState }) => (
                    <Form.Item
                      label={f.unit ? `${f.label} (${f.unit})` : f.label}
                      required={f.required}
                      htmlFor={`spec-${f.fieldKey}`}
                      validateStatus={fieldState.error ? 'error' : undefined}
                      help={fieldState.error?.message}
                      extra={f.defaultValue ? `Default: ${f.defaultValue}` : undefined}
                    >
                      {f.fieldType === 'DROPDOWN' ? (
                        <Select id={`spec-${f.fieldKey}`} allowClear value={field.value || undefined} onChange={(v) => field.onChange(v ?? '')} options={f.options.map((o) => ({ value: o, label: o }))} />
                      ) : f.fieldType === 'BOOLEAN' ? (
                        <Select id={`spec-${f.fieldKey}`} allowClear value={field.value || undefined} onChange={(v) => field.onChange(v ?? '')} options={[{ value: 'true', label: 'Yes' }, { value: 'false', label: 'No' }]} />
                      ) : f.fieldType === 'TEXTAREA' ? (
                        <Input.TextArea id={`spec-${f.fieldKey}`} rows={3} value={field.value ?? ''} onChange={field.onChange} />
                      ) : (
                        <Input id={`spec-${f.fieldKey}`} value={field.value ?? ''} onChange={field.onChange} inputMode={f.fieldType === 'TEXT' ? undefined : 'decimal'} />
                      )}
                    </Form.Item>
                  )}
                />
              </Col>
            ))}
          </Row>
        )}
      </Card>

      <Card title="Accessories & default terms" style={{ marginBottom: 16 }}>
        <Field control={form.control} name="accessoryIds" label="Compatible accessories">
          {(f) => (
            <Select {...f} mode="multiple" loading={accessories.isLoading} showSearch={{ optionFilterProp: 'label' }}
              options={[
                ...(accessories.data?.content ?? []).map((a) => ({ value: a.id, label: `${a.name} (${a.accessoryCode})` })),
                ...(machine?.accessories ?? []).filter((a) => !accessories.data?.content.some((x) => x.id === a.id)).map((a) => ({ value: a.id, label: `${a.name} (${a.accessoryCode})` })),
              ]} />
          )}
        </Field>
        <Divider />
        <Row gutter={12}>
          <Col xs={24} md={12}><Field control={form.control} name="defaultPaymentTerms" label="Default payment terms">{(f) => <Input.TextArea {...f} rows={3} />}</Field></Col>
          <Col xs={24} md={12}><Field control={form.control} name="defaultDeliveryTerms" label="Default delivery terms">{(f) => <Input.TextArea {...f} rows={3} />}</Field></Col>
        </Row>
      </Card>

      <Space>
        <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>{machine ? 'Save changes' : 'Create machine'}</Button>
        <Button onClick={onCancel}>Cancel</Button>
      </Space>
    </Form>
  )
}
