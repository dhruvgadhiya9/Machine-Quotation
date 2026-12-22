import { useState } from 'react'
import { App, Alert, Button, Card, Checkbox, Col, Divider, Form, Input, Row, Select, Space } from 'antd'
import { DeleteOutlined, PlusOutlined } from '@ant-design/icons'
import { useFieldArray, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { ApiError, api } from '../../api/client'
import { CUSTOMER_TYPES, type Customer } from '../../api/types'
import { Field, applyServerErrors, clean } from '../../components/form'
import { INDIAN_STATES } from '../../utils/format'
import { gstinSchema, mobileSchema, optionalEmail, panSchema } from '../../utils/validation'

const addressSchema = z.object({
  addressType: z.enum(['BILLING', 'SHIPPING']),
  label: z.string().max(100).optional(),
  line1: z.string().trim().min(1, 'Address line is required').max(255),
  line2: z.string().max(255).optional(),
  city: z.string().max(100).optional(),
  stateCode: z.string().optional(),
  pincode: z.string().max(12).optional(),
})

const schema = z.object({
  customerCode: z.string().max(30).regex(/^[A-Za-z0-9/_-]*$/, 'Letters, digits, / _ - only').optional(),
  customerType: z.enum(CUSTOMER_TYPES as [string, ...string[]]),
  companyName: z.string().trim().min(1, 'Company name is required').max(200),
  contactPerson: z.string().max(150).optional(),
  mobile: mobileSchema,
  alternateMobile: mobileSchema,
  email: optionalEmail,
  gstin: gstinSchema,
  pan: panSchema,
  country: z.string().max(100).optional(),
  countryCode: z.union([z.literal(''), z.string().regex(/^[A-Z]{2}$/, '2-letter ISO code')]).optional(),
  stateCode: z.string().optional(),
  city: z.string().max(100).optional(),
  pincode: z.string().max(12).optional(),
  notes: z.string().max(4000).optional(),
  addresses: z.array(addressSchema),
})
type Values = z.infer<typeof schema>

const stateOptions = INDIAN_STATES.map((s) => ({ value: s.code, label: `${s.name} (${s.code})` }))
const typeLabel = (t: string) => t.charAt(0) + t.slice(1).toLowerCase()

/**
 * Create/edit customer form. Used on the customer pages and inside the quotation builder (modal),
 * so a customer can be added without leaving a draft quotation.
 */
export function CustomerForm({ customer, onSaved, onCancel, compact }: { customer?: Customer; onSaved: (c: Customer) => void; onCancel?: () => void; compact?: boolean }) {
  const { message } = App.useApp()
  const [duplicateWarning, setDuplicateWarning] = useState<string | null>(null)
  const isNew = !customer
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: {
      customerCode: customer?.customerCode ?? '',
      customerType: customer?.customerType ?? 'MANUFACTURER',
      companyName: customer?.companyName ?? '',
      contactPerson: customer?.contactPerson ?? '',
      mobile: customer?.mobile ?? '',
      alternateMobile: customer?.alternateMobile ?? '',
      email: customer?.email ?? '',
      gstin: customer?.gstin ?? '',
      pan: customer?.pan ?? '',
      country: customer?.country ?? 'India',
      countryCode: customer?.countryCode ?? 'IN',
      stateCode: customer?.stateCode,
      city: customer?.city ?? '',
      pincode: customer?.pincode ?? '',
      notes: customer?.notes ?? '',
      addresses: isNew ? [{ addressType: 'BILLING', line1: '', line2: '', city: '', stateCode: undefined, pincode: '', label: '' }] : [],
    },
  })
  const addresses = useFieldArray({ control: form.control, name: 'addresses' })

  const save = async (values: Values, confirmDuplicate: boolean) => {
    const state = INDIAN_STATES.find((s) => s.code === values.stateCode)?.name
    const { addresses: addressValues, ...rest } = values
    const body = {
      ...clean(rest),
      state,
      confirmDuplicate,
      version: customer?.version,
      addresses: isNew
        ? addressValues.map((a, i) => ({ ...clean(a), state: INDIAN_STATES.find((s) => s.code === a.stateCode)?.name, defaultAddress: i === 0 || undefined }))
        : undefined,
      contacts: isNew && values.contactPerson ? [{ name: values.contactPerson, mobile: values.mobile || undefined, email: values.email || undefined, primary: true }] : undefined,
    }
    try {
      const saved = isNew ? await api.post<Customer>('/customers', body) : await api.put<Customer>(`/customers/${customer.id}`, body)
      message.success(isNew ? `Customer ${saved.customerCode} created` : 'Customer saved')
      setDuplicateWarning(null)
      onSaved(saved)
    } catch (e) {
      if (e instanceof ApiError && e.status === 409 && e.fieldErrors.some((f) => f.field === 'confirmDuplicate')) {
        setDuplicateWarning(e.message)
        return
      }
      message.error(applyServerErrors(e, form.setError))
    }
  }

  const onSubmit = form.handleSubmit((v) => save(v, false))
  const col = compact ? { xs: 24, md: 12 } : { xs: 24, md: 12, xl: 8 }

  return (
    <Form layout="vertical" onFinish={onSubmit}>
      {duplicateWarning && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 16 }}
          title={duplicateWarning}
          action={<Button size="small" onClick={form.handleSubmit((v) => save(v, true))}>Save anyway</Button>}
        />
      )}
      <Row gutter={12}>
        <Col {...col}>
          <Field control={form.control} name="companyName" label="Company / customer name" required>{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="customerType" label="Customer type" required>
            {(f) => <Select {...f} options={CUSTOMER_TYPES.map((t) => ({ value: t, label: typeLabel(t) }))} />}
          </Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="customerCode" label="Customer code" extra={isNew ? 'Leave empty to generate automatically' : undefined}>
            {(f) => <Input {...f} maxLength={30} />}
          </Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="contactPerson" label="Contact person">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="mobile" label="Mobile">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="alternateMobile" label="Alternate mobile">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="email" label="Email">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="gstin" label="GSTIN" extra="State code and PAN are taken from the GSTIN">{(f) => <Input {...f} maxLength={15} style={{ textTransform: 'uppercase' }} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="pan" label="PAN">{(f) => <Input {...f} maxLength={10} style={{ textTransform: 'uppercase' }} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="stateCode" label="State">{(f) => <Select {...f} allowClear showSearch={{ optionFilterProp: 'label' }} options={stateOptions} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="city" label="City">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="pincode" label="PIN code">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="country" label="Country">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col {...col}>
          <Field control={form.control} name="countryCode" label="Country code" extra="IN for India; other codes make the default supply type export">{(f) => <Input {...f} maxLength={2} style={{ textTransform: 'uppercase' }} />}</Field>
        </Col>
        <Col span={24}>
          <Field control={form.control} name="notes" label="Notes">{(f) => <Input.TextArea {...f} rows={2} />}</Field>
        </Col>
      </Row>

      {isNew && (
        <>
          <Divider titlePlacement="start" plain>Addresses</Divider>
          <Space orientation="vertical" style={{ width: '100%' }}>
            {addresses.fields.map((a, i) => (
              <Card
                key={a.id}
                size="small"
                title={`Address ${i + 1}`}
                extra={addresses.fields.length > 1 && <Button type="text" danger icon={<DeleteOutlined />} onClick={() => addresses.remove(i)} aria-label="Remove address" />}
              >
                <Row gutter={12}>
                  <Col xs={24} md={8}>
                    <Field control={form.control} name={`addresses.${i}.addressType`} label="Type">
                      {(f) => <Select {...f} options={[{ value: 'BILLING', label: 'Billing' }, { value: 'SHIPPING', label: 'Shipping' }]} />}
                    </Field>
                  </Col>
                  <Col xs={24} md={16}>
                    <Field control={form.control} name={`addresses.${i}.label`} label="Label">{(f) => <Input {...f} placeholder="e.g. Head office, Factory" />}</Field>
                  </Col>
                  <Col xs={24} md={12}>
                    <Field control={form.control} name={`addresses.${i}.line1`} label="Address line 1" required>{(f) => <Input {...f} />}</Field>
                  </Col>
                  <Col xs={24} md={12}>
                    <Field control={form.control} name={`addresses.${i}.line2`} label="Address line 2">{(f) => <Input {...f} />}</Field>
                  </Col>
                  <Col xs={24} md={8}>
                    <Field control={form.control} name={`addresses.${i}.city`} label="City">{(f) => <Input {...f} />}</Field>
                  </Col>
                  <Col xs={24} md={8}>
                    <Field control={form.control} name={`addresses.${i}.stateCode`} label="State">{(f) => <Select {...f} allowClear showSearch={{ optionFilterProp: 'label' }} options={stateOptions} />}</Field>
                  </Col>
                  <Col xs={24} md={8}>
                    <Field control={form.control} name={`addresses.${i}.pincode`} label="PIN code">{(f) => <Input {...f} />}</Field>
                  </Col>
                </Row>
              </Card>
            ))}
            <Button icon={<PlusOutlined />} onClick={() => addresses.append({ addressType: 'SHIPPING', line1: '', line2: '', city: '', stateCode: undefined, pincode: '', label: '' })}>
              Add address
            </Button>
          </Space>
        </>
      )}

      <Space style={{ marginTop: 16 }}>
        <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>{isNew ? 'Create customer' : 'Save changes'}</Button>
        {onCancel && <Button onClick={onCancel}>Cancel</Button>}
      </Space>
    </Form>
  )
}

export function AddressForm({ initial, onSubmit, onCancel }: { initial?: Partial<z.infer<typeof addressSchema>> & { defaultAddress?: boolean }; onSubmit: (v: Record<string, unknown>) => Promise<void>; onCancel: () => void }) {
  const form = useForm<z.infer<typeof addressSchema> & { defaultAddress: boolean }>({
    resolver: zodResolver(addressSchema.extend({ defaultAddress: z.boolean() })),
    defaultValues: { addressType: 'BILLING', label: '', line1: '', line2: '', city: '', stateCode: undefined, pincode: '', defaultAddress: false, ...initial },
  })
  const submit = form.handleSubmit(async (v) => {
    await onSubmit({ ...clean(v), state: INDIAN_STATES.find((s) => s.code === v.stateCode)?.name, defaultAddress: v.defaultAddress })
  })
  return (
    <Form layout="vertical" onFinish={submit}>
      <Row gutter={12}>
        <Col xs={24} md={12}>
          <Field control={form.control} name="addressType" label="Type">{(f) => <Select {...f} options={[{ value: 'BILLING', label: 'Billing' }, { value: 'SHIPPING', label: 'Shipping' }]} />}</Field>
        </Col>
        <Col xs={24} md={12}>
          <Field control={form.control} name="label" label="Label">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col span={24}>
          <Field control={form.control} name="line1" label="Address line 1" required>{(f) => <Input {...f} />}</Field>
        </Col>
        <Col span={24}>
          <Field control={form.control} name="line2" label="Address line 2">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col xs={24} md={8}>
          <Field control={form.control} name="city" label="City">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col xs={24} md={8}>
          <Field control={form.control} name="stateCode" label="State">{(f) => <Select {...f} allowClear showSearch={{ optionFilterProp: 'label' }} options={stateOptions} />}</Field>
        </Col>
        <Col xs={24} md={8}>
          <Field control={form.control} name="pincode" label="PIN code">{(f) => <Input {...f} />}</Field>
        </Col>
        <Col span={24}>
          <Field control={form.control} name="defaultAddress">{(f) => <Checkbox checked={f.value as unknown as boolean} onChange={(e) => f.onChange(e.target.checked)}>Default for this type</Checkbox>}</Field>
        </Col>
      </Row>
      <Space>
        <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>Save address</Button>
        <Button onClick={onCancel}>Cancel</Button>
      </Space>
    </Form>
  )
}
