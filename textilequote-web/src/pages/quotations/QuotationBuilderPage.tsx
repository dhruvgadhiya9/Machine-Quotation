import { useEffect, useMemo, useRef, useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router-dom'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Avatar, Button, Card, Col, DatePicker, Drawer, Dropdown, Empty, Form, Input, List, Modal, Result, Row, Select, Space, Spin, Steps, Switch, Table, Tag, Tooltip } from 'antd'
import { ArrowDownOutlined, ArrowUpOutlined, DeleteOutlined, PictureOutlined, PlusOutlined, UnorderedListOutlined } from '@ant-design/icons'
import dayjs from 'dayjs'
import { ApiError, api, type Page } from '../../api/client'
import {
  GST_CLASSIFICATIONS, SUPPLY_TYPES, type Accessory, type ChargeType, type Customer, type CustomerSummary, type DiscountType,
  type ItemRequest, type Machine, type MachineCategory, type MachineSummary, type Quotation, type QuotationDefaults,
  type QuotationRequest, type QuotationTemplate, type QuotationVersion, type TaxRate,
} from '../../api/types'
import { ErrorState, Loading, PageHeader } from '../../components/common'
import { formatMoney } from '../../utils/format'
import { CustomerForm } from '../customers/CustomerForm'
import { QuotationView, TotalsCard, taxCell } from './QuotationView'

type Line = ItemRequest & { _key: number }
type FormState = Omit<QuotationRequest, 'items'> & { items: Line[] }

let keySeq = 0
const nextKey = () => ++keySeq

const MONEY = /^\d{0,13}(\.\d{0,2})?$/
const QTY = /^\d{0,9}(\.\d{0,3})?$/
const CHARGE_LABELS: Record<ChargeType, string> = {
  INSTALLATION: 'Installation charges',
  TRANSPORTATION: 'Transportation charges',
  PACKING: 'Packing & forwarding',
  OTHER: 'Other charge',
}

/** Removes client-only keys and blank strings before the request goes to the server. */
export function toRequest(form: FormState): QuotationRequest {
  const blank = (v: unknown) => (typeof v === 'string' && v.trim() === '' ? undefined : v)
  const out: Record<string, unknown> = {}
  for (const [k, v] of Object.entries(form)) if (k !== 'items') out[k] = blank(v)
  out.items = form.items.map(({ _key: _ignored, ...line }) => {
    const l: Record<string, unknown> = {}
    for (const [k, v] of Object.entries(line)) l[k] = k === 'description' ? v : blank(v)
    return l
  })
  return out as unknown as QuotationRequest
}

function fromQuotation(q: Quotation): FormState {
  const v = q.current
  return {
    customerId: v.customerId, billingAddressId: v.billingAddressId, shippingAddressId: v.shippingAddressId,
    subject: v.subject, reference: v.reference, quotationDate: v.quotationDate, validUntil: v.validUntil,
    currency: v.currency, templateCode: v.templateCode, supplyType: v.supplyType,
    documentDiscountType: v.documentDiscountType, documentDiscountValue: v.documentDiscountType === 'NONE' ? '' : v.documentDiscountValue,
    roundOff: v.roundOffEnabled, paymentTerms: v.paymentTerms, deliveryTerms: v.deliveryTerms, warrantyTerms: v.warrantyTerms,
    installationTerms: v.installationTerms, validityTerms: v.validityTerms, otherConditions: v.otherConditions,
    customerNotes: v.customerNotes, internalNotes: v.internalNotes, version: q.version,
    items: v.items.map((it) => ({
      _key: nextKey(), itemType: it.itemType, machineId: it.machineId, accessoryId: it.accessoryId, chargeType: it.chargeType,
      name: it.name, description: it.description ?? '', hsnCode: it.hsnCode, unit: it.unit, quantity: String(Number(it.quantity)),
      unitPrice: it.unitPrice, pricingType: it.pricingType, discountType: it.discountType,
      discountValue: it.discountType === 'NONE' ? '' : it.discountValue, gstClassification: it.gstClassification,
      gstRate: Number(it.gstRate).toFixed(2), showSpecs: it.showSpecs,
      specifications: it.itemType === 'MACHINE' ? it.specifications : undefined,
    })),
  }
}

export function QuotationBuilderPage() {
  const { id } = useParams()
  const quotationId = id ? Number(id) : undefined
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const { message } = App.useApp()
  const queryClient = useQueryClient()

  const existing = useQuery({ queryKey: ['quotation', id], queryFn: () => api.get<Quotation>(`/quotations/${id}`), enabled: !!id })
  const defaults = useQuery({ queryKey: ['quotation-defaults'], queryFn: () => api.get<QuotationDefaults>('/quotations/defaults'), enabled: !id })
  const [form, setForm] = useState<FormState | null>(null)
  const [step, setStep] = useState(0)
  const [calc, setCalc] = useState<QuotationVersion | null>(null)
  const [calcError, setCalcError] = useState<ApiError | null>(null)
  const [calculating, setCalculating] = useState(false)
  const [saving, setSaving] = useState(false)
  const seq = useRef(0)

  // initialise from the existing draft or from company defaults
  useEffect(() => {
    if (form) return
    if (id && existing.data) setForm(fromQuotation(existing.data))
    if (!id && defaults.data) {
      const d = defaults.data
      const customerId = params.get('customerId') ? Number(params.get('customerId')) : undefined
      setForm({
        customerId, quotationDate: d.quotationDate, validUntil: d.validUntil, currency: d.currency, templateCode: d.templateCode,
        roundOff: d.roundOff, paymentTerms: d.paymentTerms, deliveryTerms: d.deliveryTerms, warrantyTerms: d.warrantyTerms,
        installationTerms: d.installationTerms, otherConditions: d.otherConditions, documentDiscountType: 'NONE', items: [],
      })
    }
  }, [id, existing.data, defaults.data, form, params])

  // live server-side calculation (debounced); the client never computes money
  const requestJson = useMemo(() => (form?.customerId ? JSON.stringify(toRequest(form)) : null), [form])
  useEffect(() => {
    if (!requestJson) {
      setCalc(null)
      return
    }
    const mine = ++seq.current
    setCalculating(true)
    const timer = setTimeout(async () => {
      try {
        const result = await api.post<QuotationVersion>('/quotations/calculate', JSON.parse(requestJson), { params: { quotationId } })
        if (mine === seq.current) {
          setCalc(result)
          setCalcError(null)
        }
      } catch (e) {
        if (mine === seq.current) setCalcError(e instanceof ApiError ? e : new ApiError(0, 'Calculation failed', []))
      } finally {
        if (mine === seq.current) setCalculating(false)
      }
    }, 350)
    return () => clearTimeout(timer)
  }, [requestJson, quotationId])

  if (id && existing.isLoading) return <Loading />
  if (id && existing.isError) return <ErrorState error={existing.error} />
  if (!id && defaults.isError) return <ErrorState error={defaults.error} />
  if (existing.data && !existing.data.actions.canEdit) {
    return <Result status="warning" title="This quotation can no longer be edited" subTitle={`It is ${existing.data.status.replace(/_/g, ' ').toLowerCase()}. Create a revision to make changes.`}
      extra={<Button onClick={() => navigate(`/quotations/${id}`)}>Back to quotation</Button>} />
  }
  if (!form) return <Loading />

  const update = (patch: Partial<FormState>) => setForm((f) => (f ? { ...f, ...patch } : f))
  const updateLine = (key: number, patch: Partial<ItemRequest>) =>
    setForm((f) => (f ? { ...f, items: f.items.map((l) => (l._key === key ? { ...l, ...patch } : l)) } : f))
  const lineErrors = new Map<number, string>()
  calcError?.fieldErrors.forEach((fe) => {
    const m = /^items\[(\d+)]/.exec(fe.field)
    if (m) lineErrors.set(Number(m[1]), fe.message)
  })

  const save = async () => {
    if (!form.customerId) {
      setStep(0)
      message.error('Select a customer first')
      return
    }
    setSaving(true)
    try {
      const body = toRequest(form)
      const saved = quotationId ? await api.put<Quotation>(`/quotations/${quotationId}`, body) : await api.post<Quotation>('/quotations', body)
      queryClient.setQueryData(['quotation', String(saved.id)], saved)
      queryClient.invalidateQueries({ queryKey: ['quotations'] })
      message.success(quotationId ? 'Draft saved' : `Draft ${saved.quotationNumber} created`)
      navigate(`/quotations/${saved.id}`)
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) message.error('This quotation was changed by someone else. Reload the page to get the latest version.')
      else message.error(e instanceof Error ? e.message : 'Save failed')
    } finally {
      setSaving(false)
    }
  }

  const steps = [
    { title: 'Customer', content: <CustomerStep form={form} update={update} /> },
    { title: 'Items', content: <ItemsStep form={form} setForm={setForm} updateLine={updateLine} calc={calc} lineErrors={lineErrors} /> },
    { title: 'Pricing & terms', content: <TermsStep form={form} update={update} /> },
    { title: 'Review', content: calc ? <QuotationView version={calc} showInternal /> : <Empty description="Select a customer and add items to preview the quotation" /> },
  ]

  return (
    <>
      <PageHeader
        title={existing.data ? `Edit ${existing.data.quotationNumber}` : 'New quotation'}
        subtitle={existing.data ? `Version ${existing.data.currentVersionNo} · draft` : 'The quotation number is assigned when the draft is saved'}
        actions={
          <>
            <Button onClick={() => navigate(quotationId ? `/quotations/${quotationId}` : '/quotations')}>Cancel</Button>
            <Button type="primary" loading={saving} onClick={save} disabled={!!calcError && calcError.status !== 0}>Save draft</Button>
          </>
        }
      />
      <Steps current={step} onChange={setStep} items={steps.map((s) => ({ title: s.title }))} style={{ marginBottom: 20 }} />
      <Row gutter={[16, 16]}>
        <Col xs={24} xl={step === 3 ? 24 : 17}>
          {calcError && (
            <Alert type="error" showIcon style={{ marginBottom: 16 }} title={calcError.message}
              description={calcError.fieldErrors.length > 1 ? calcError.fieldErrors.map((f) => f.message).join(' · ') : undefined} />
          )}
          {steps[step].content}
          <Space style={{ marginTop: 16 }}>
            {step > 0 && <Button onClick={() => setStep(step - 1)}>Back</Button>}
            {step < steps.length - 1 && <Button type="primary" ghost onClick={() => setStep(step + 1)} disabled={step === 0 && !form.customerId}>Next</Button>}
            {step === steps.length - 1 && <Button type="primary" loading={saving} onClick={save}>Save draft</Button>}
          </Space>
        </Col>
        {step !== 3 && (
          <Col xs={24} xl={7}>
            <div style={{ position: 'sticky', top: 16 }}>
              <Spin spinning={calculating} delay={300}>
                {calc ? <TotalsCard version={calc} compact /> : <Card size="small" title="Totals"><span className="muted">Totals appear once a customer is selected.</span></Card>}
              </Spin>
            </div>
          </Col>
        )}
      </Row>
    </>
  )
}

// ---- step 1: customer -----------------------------------------------------------------------------

function CustomerStep({ form, update }: { form: FormState; update: (p: Partial<FormState>) => void }) {
  const [search, setSearch] = useState('')
  const [creating, setCreating] = useState(false)
  const queryClient = useQueryClient()
  const options = useQuery({
    queryKey: ['customers', 'picker', search],
    queryFn: () => api.get<Page<CustomerSummary>>('/customers', { params: { q: search || undefined, status: 'ACTIVE', size: 20 } }),
    placeholderData: keepPreviousData,
  })
  const customer = useQuery({ queryKey: ['customer', String(form.customerId)], queryFn: () => api.get<Customer>(`/customers/${form.customerId}`), enabled: !!form.customerId })
  const c = customer.data

  const select = async (customerId: number, loaded?: Customer) => {
    const full: Customer = loaded ?? (await queryClient.fetchQuery<Customer>({ queryKey: ['customer', String(customerId)], queryFn: () => api.get<Customer>(`/customers/${customerId}`) }))
    const defaults = await api.get<QuotationDefaults>('/quotations/defaults', { params: { customerId } })
    update({
      customerId,
      billingAddressId: full.addresses.find((a) => a.addressType === 'BILLING' && a.defaultAddress)?.id,
      shippingAddressId: full.addresses.find((a) => a.addressType === 'SHIPPING' && a.defaultAddress)?.id,
      supplyType: defaults.supplyType,
    })
  }
  const addressOptions = (type: 'BILLING' | 'SHIPPING') =>
    (c?.addresses ?? []).filter((a) => a.addressType === type).map((a) => ({ value: a.id, label: `${a.label ? a.label + ' — ' : ''}${a.formatted}` }))

  return (
    <Card title="Customer">
      <Form layout="vertical">
        <Form.Item label="Customer" required>
          <Space.Compact style={{ width: '100%' }}>
            <Select
              style={{ width: '100%' }}
              placeholder="Search by name, mobile, GSTIN or code"
              value={form.customerId}
              onChange={(v) => select(v)}
              showSearch={{ filterOption: false, onSearch: setSearch }}
              loading={options.isFetching}
              options={[
                ...(options.data?.content ?? []).map((o) => ({ value: o.id, label: `${o.companyName} · ${o.customerCode}${o.city ? ' · ' + o.city : ''}` })),
                ...(c && !options.data?.content.some((o) => o.id === c.id) ? [{ value: c.id, label: `${c.companyName} · ${c.customerCode}` }] : []),
              ]}
            />
            <Button icon={<PlusOutlined />} onClick={() => setCreating(true)}>New customer</Button>
          </Space.Compact>
        </Form.Item>
        {c && (
          <>
            <Alert type="info" style={{ marginBottom: 16 }} title={c.companyName}
              description={[c.contactPerson, c.mobile, c.gstin && `GSTIN ${c.gstin}`, c.state && `${c.state} (${c.stateCode ?? '—'})`, c.country].filter(Boolean).join(' · ')} />
            <Row gutter={12}>
              <Col xs={24} md={12}>
                <Form.Item label="Billing address" extra={addressOptions('BILLING').length === 0 ? 'No billing address on file — add one on the customer page' : undefined}>
                  <Select allowClear value={form.billingAddressId} onChange={(v) => update({ billingAddressId: v })} options={addressOptions('BILLING')} />
                </Form.Item>
              </Col>
              <Col xs={24} md={12}>
                <Form.Item label="Shipping address" extra="Determines the place of supply; leave empty to use the billing address">
                  <Select allowClear value={form.shippingAddressId} onChange={(v) => update({ shippingAddressId: v })} options={addressOptions('SHIPPING')} />
                </Form.Item>
              </Col>
            </Row>
          </>
        )}
      </Form>
      {creating && (
        <Modal open width={900} title="New customer" footer={null} onCancel={() => setCreating(false)} destroyOnHidden>
          <CustomerForm compact onCancel={() => setCreating(false)} onSaved={(saved) => {
            setCreating(false)
            queryClient.setQueryData(['customer', String(saved.id)], saved)
            queryClient.invalidateQueries({ queryKey: ['customers'] })
            select(saved.id, saved)
          }} />
        </Modal>
      )}
    </Card>
  )
}

// ---- step 2: items --------------------------------------------------------------------------------

function ItemsStep({ form, setForm, updateLine, calc, lineErrors }: {
  form: FormState
  setForm: React.Dispatch<React.SetStateAction<FormState | null>>
  updateLine: (key: number, patch: Partial<ItemRequest>) => void
  calc: QuotationVersion | null
  lineErrors: Map<number, string>
}) {
  const { message } = App.useApp()
  const [picker, setPicker] = useState(false)
  const [suggested, setSuggested] = useState<Machine | null>(null)
  const [specLine, setSpecLine] = useState<number | null>(null)
  const [accessorySearch, setAccessorySearch] = useState('')
  const taxRates = useQuery({ queryKey: ['tax-rates'], queryFn: () => api.get<TaxRate[]>('/tax-rates') })
  const accessories = useQuery({
    queryKey: ['accessories', 'picker', accessorySearch],
    queryFn: () => api.get<Page<Accessory>>('/accessories', { params: { q: accessorySearch || undefined, status: 'ACTIVE', size: 20 } }),
    placeholderData: keepPreviousData,
  })
  const currency = form.currency ?? 'INR'
  const rateOptions = Array.from(new Set((taxRates.data ?? []).filter((t) => t.active && (t.classification === 'TAXABLE' || t.classification === 'ZERO_RATED')).map((t) => Number(t.rate).toFixed(2))))
    .map((r) => ({ value: r, label: `${Number(r)}%` }))

  const addLine = (line: ItemRequest) => setForm((f) => (f ? { ...f, items: [...f.items, { ...line, _key: nextKey() }] } : f))
  const move = (index: number, delta: number) => setForm((f) => {
    if (!f) return f
    const items = [...f.items]
    const [x] = items.splice(index, 1)
    items.splice(index + delta, 0, x)
    return { ...f, items }
  })
  const addMachine = async (m: MachineSummary) => {
    const full = await api.get<Machine>(`/machines/${m.id}`)
    if (full.currency !== currency) {
      message.warning(`${full.name} is priced in ${full.currency}; enter the selling price in ${currency}.`)
    }
    addLine({
      itemType: 'MACHINE', machineId: full.id, quantity: '1', unitPrice: full.currency === currency ? full.standardPrice : '',
      pricingType: full.pricingType, gstClassification: full.gstClassification, gstRate: Number(full.gstRate).toFixed(2), discountType: 'NONE', showSpecs: true,
    })
    setForm((f) => {
      if (!f || f.items.some((l) => l.itemType === 'MACHINE' && l.machineId !== full.id)) return f
      return { ...f, paymentTerms: full.defaultPaymentTerms ?? f.paymentTerms, deliveryTerms: full.defaultDeliveryTerms ?? f.deliveryTerms }
    })
    setSuggested(full.accessories.some((a) => a.status === 'ACTIVE') ? full : null)
    message.success(`${full.name} added`)
  }
  const addAccessory = (a: { id: number; standardPrice: string; pricingType?: Accessory['pricingType']; gstClassification?: Accessory['gstClassification']; gstRate?: string; currency?: string }) =>
    addLine({
      itemType: 'ACCESSORY', accessoryId: a.id, quantity: '1', unitPrice: !a.currency || a.currency === currency ? a.standardPrice : '',
      pricingType: a.pricingType, gstClassification: a.gstClassification, gstRate: a.gstRate ? Number(a.gstRate).toFixed(2) : undefined, discountType: 'NONE',
    })
  const addCharge = (type: ChargeType) =>
    addLine({ itemType: 'CHARGE', chargeType: type, name: type === 'OTHER' ? '' : undefined, quantity: '1', unitPrice: '0', pricingType: 'TAX_EXCLUSIVE', gstClassification: 'TAXABLE', gstRate: '18.00', discountType: 'NONE' })

  return (
    <Card
      title="Items"
      extra={
        <Space wrap>
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setPicker(true)}>Add machine</Button>
          <Select style={{ width: 220 }} placeholder="Add accessory" value={null} showSearch={{ filterOption: false, onSearch: setAccessorySearch }}
            options={(accessories.data?.content ?? []).map((a) => ({ value: a.id, label: `${a.name} · ${formatMoney(a.standardPrice, a.currency)}` }))}
            onChange={(v) => { const a = accessories.data?.content.find((x) => x.id === v); if (a) addAccessory(a) }} />
          <Dropdown menu={{ items: (Object.keys(CHARGE_LABELS) as ChargeType[]).map((k) => ({ key: k, label: CHARGE_LABELS[k] })), onClick: ({ key }) => addCharge(key as ChargeType) }}>
            <Button icon={<PlusOutlined />}>Add charge</Button>
          </Dropdown>
        </Space>
      }
    >
      {suggested && (
        <Alert type="success" closable onClose={() => setSuggested(null)} style={{ marginBottom: 12 }} title={`Accessories for ${suggested.name}`}
          description={
            <Space wrap>
              {suggested.accessories.filter((a) => a.status === 'ACTIVE').map((a) => (
                <Button key={a.id} size="small" icon={<PlusOutlined />} disabled={form.items.some((l) => l.accessoryId === a.id)} onClick={() => addAccessory({ ...a, currency: suggested.currency })}>
                  {a.name} · {formatMoney(a.standardPrice, suggested.currency)}
                </Button>
              ))}
            </Space>
          } />
      )}
      {form.items.length === 0 ? (
        <Empty description="No items yet. Add machines, accessories or charges." />
      ) : (
        <Table<Line>
          size="small"
          rowKey="_key"
          pagination={false}
          dataSource={form.items}
          scroll={{ x: 1250 }}
          rowClassName={(_, i) => (lineErrors.has(i) ? 'row-error' : '')}
          columns={[
            {
              title: 'Item',
              width: 260,
              render: (_, l, i) => {
                const c = calc?.items[i]
                return (
                  <>
                    {l.itemType === 'CHARGE' ? (
                      <Input size="small" value={l.name ?? ''} placeholder={l.chargeType === 'OTHER' ? 'Describe the charge' : CHARGE_LABELS[l.chargeType ?? 'OTHER']} onChange={(e) => updateLine(l._key, { name: e.target.value })} />
                    ) : (
                      <div>{c?.name ?? '…'} <Tag>{l.itemType === 'MACHINE' ? 'Machine' : 'Accessory'}</Tag></div>
                    )}
                    {c && l.itemType !== 'CHARGE' && <div className="muted">{c.itemCode}{c.cataloguePrice && ` · list ${formatMoney(c.cataloguePrice, currency)}`}</div>}
                    {lineErrors.has(i) && <div style={{ color: '#cf1322', fontSize: 12 }}>{lineErrors.get(i)}</div>}
                  </>
                )
              },
            },
            {
              title: 'Qty', width: 80,
              render: (_, l) => <Input size="small" value={l.quantity} inputMode="decimal" aria-label="Quantity" onChange={(e) => QTY.test(e.target.value) && updateLine(l._key, { quantity: e.target.value })} />,
            },
            {
              title: 'Unit price', width: 150,
              render: (_, l) => (
                <Space.Compact size="small">
                  <Input size="small" value={l.unitPrice ?? ''} inputMode="decimal" aria-label="Unit price" style={{ width: 100 }} onChange={(e) => MONEY.test(e.target.value) && updateLine(l._key, { unitPrice: e.target.value })} />
                  <Tooltip title={l.pricingType === 'TAX_INCLUSIVE' ? 'Price includes GST' : 'GST added on top'}>
                    <Button size="small" onClick={() => updateLine(l._key, { pricingType: l.pricingType === 'TAX_INCLUSIVE' ? 'TAX_EXCLUSIVE' : 'TAX_INCLUSIVE' })}>{l.pricingType === 'TAX_INCLUSIVE' ? 'incl' : 'excl'}</Button>
                  </Tooltip>
                </Space.Compact>
              ),
            },
            {
              title: 'Discount', width: 170,
              render: (_, l) => (
                <Space.Compact size="small">
                  <Select size="small" style={{ width: 72 }} value={l.discountType ?? 'NONE'} onChange={(v: DiscountType) => updateLine(l._key, { discountType: v, discountValue: v === 'NONE' ? '' : l.discountValue })}
                    options={[{ value: 'NONE', label: '—' }, { value: 'PERCENT', label: '%' }, { value: 'FIXED', label: currency }]} />
                  <Input size="small" style={{ width: 90 }} disabled={(l.discountType ?? 'NONE') === 'NONE'} value={l.discountValue ?? ''} inputMode="decimal" aria-label="Discount"
                    onChange={(e) => MONEY.test(e.target.value) && updateLine(l._key, { discountValue: e.target.value })} />
                </Space.Compact>
              ),
            },
            {
              title: 'GST', width: 200,
              render: (_, l) => {
                const carries = l.gstClassification === 'TAXABLE' || l.gstClassification === 'ZERO_RATED'
                return (
                  <Space.Compact size="small">
                    <Select size="small" style={{ width: 110 }} value={l.gstClassification} options={GST_CLASSIFICATIONS} popupMatchSelectWidth={false}
                      onChange={(v) => updateLine(l._key, { gstClassification: v, gstRate: v === 'TAXABLE' || v === 'ZERO_RATED' ? (l.gstRate && Number(l.gstRate) > 0 ? l.gstRate : '18.00') : '0.00' })} />
                    <Select size="small" style={{ width: 80 }} value={carries ? l.gstRate : '0.00'} disabled={!carries} options={carries ? rateOptions : [{ value: '0.00', label: '0%' }]} onChange={(v) => updateLine(l._key, { gstRate: v })} />
                  </Space.Compact>
                )
              },
            },
            { title: 'Taxable', align: 'right', width: 120, render: (_, __, i) => (calc?.items[i] ? formatMoney(calc.items[i].taxableAmount, currency) : '…') },
            { title: 'Tax', align: 'right', width: 150, render: (_, __, i) => (calc?.items[i] ? taxCell(calc.items[i], currency) : '…') },
            { title: 'Total', align: 'right', width: 120, render: (_, __, i) => <strong>{calc?.items[i] ? formatMoney(calc.items[i].totalAmount, currency) : '…'}</strong> },
            {
              title: '', width: 130, fixed: 'right',
              render: (_, l, i) => (
                <Space size={0}>
                  {l.itemType === 'MACHINE' && <Tooltip title="Specifications"><Button type="text" size="small" icon={<UnorderedListOutlined />} onClick={() => setSpecLine(l._key)} aria-label="Edit specifications" /></Tooltip>}
                  <Button type="text" size="small" icon={<ArrowUpOutlined />} disabled={i === 0} onClick={() => move(i, -1)} aria-label="Move up" />
                  <Button type="text" size="small" icon={<ArrowDownOutlined />} disabled={i === form.items.length - 1} onClick={() => move(i, 1)} aria-label="Move down" />
                  <Button type="text" size="small" danger icon={<DeleteOutlined />} aria-label="Remove line"
                    onClick={() => setForm((f) => (f ? { ...f, items: f.items.filter((x) => x._key !== l._key) } : f))} />
                </Space>
              ),
            },
          ]}
        />
      )}
      <MachinePicker open={picker} onClose={() => setPicker(false)} onAdd={addMachine} />
      {specLine !== null && (() => {
        const index = form.items.findIndex((l) => l._key === specLine)
        const line = form.items[index]
        if (!line) return null
        return (
          <SpecsModal
            initial={line.specifications ?? calc?.items[index]?.specifications ?? []}
            showSpecs={line.showSpecs ?? true}
            onCancel={() => setSpecLine(null)}
            onSave={(specifications, showSpecs) => { updateLine(line._key, { specifications, showSpecs }); setSpecLine(null) }}
          />
        )
      })()}
    </Card>
  )
}

function MachinePicker({ open, onClose, onAdd }: { open: boolean; onClose: () => void; onAdd: (m: MachineSummary) => Promise<void> }) {
  const [q, setQ] = useState('')
  const [categoryId, setCategoryId] = useState<number>()
  const [adding, setAdding] = useState<number>()
  const categories = useQuery({ queryKey: ['categories', 'ACTIVE'], queryFn: () => api.get<MachineCategory[]>('/machine-categories', { params: { status: 'ACTIVE' } }), enabled: open })
  const machines = useQuery({
    queryKey: ['machines', 'picker', q, categoryId],
    queryFn: () => api.get<Page<MachineSummary>>('/machines', { params: { q: q || undefined, categoryId, status: 'ACTIVE', size: 30 } }),
    enabled: open,
    placeholderData: keepPreviousData,
  })
  return (
    <Drawer open={open} onClose={onClose} title="Add machine" size={560}>
      <Space wrap style={{ marginBottom: 12 }}>
        <Input.Search placeholder="Name, code, model, brand" allowClear onSearch={setQ} style={{ width: 260 }} />
        <Select placeholder="Category" allowClear style={{ width: 200 }} value={categoryId} onChange={setCategoryId} options={(categories.data ?? []).map((c) => ({ value: c.id, label: c.name }))} />
      </Space>
      <List
        loading={machines.isFetching}
        dataSource={machines.data?.content}
        locale={{ emptyText: 'No active machines match' }}
        renderItem={(m) => (
          <List.Item actions={[<Button key="a" type="primary" size="small" loading={adding === m.id} onClick={async () => { setAdding(m.id); try { await onAdd(m) } finally { setAdding(undefined) } }}>Add</Button>]}>
            <List.Item.Meta
              avatar={<Avatar shape="square" size={52} src={m.primaryImageUrl} icon={!m.primaryImageUrl && <PictureOutlined />} />}
              title={m.name}
              description={<>{[m.machineCode, m.category.name, m.brand, m.modelNumber].filter(Boolean).join(' · ')}<div>{formatMoney(m.standardPrice, m.currency)} {m.pricingType === 'TAX_INCLUSIVE' ? 'incl.' : '+'} GST {Number(m.gstRate)}%</div></>}
            />
          </List.Item>
        )}
      />
    </Drawer>
  )
}

function SpecsModal({ initial, showSpecs, onCancel, onSave }: { initial: { label: string; value: string }[]; showSpecs: boolean; onCancel: () => void; onSave: (s: { label: string; value: string }[], show: boolean) => void }) {
  const [rows, setRows] = useState(initial.map((s) => ({ ...s })))
  const [show, setShow] = useState(showSpecs)
  const set = (i: number, patch: Partial<{ label: string; value: string }>) => setRows((r) => r.map((x, j) => (j === i ? { ...x, ...patch } : x)))
  const valid = rows.every((r) => r.label.trim() && r.value.trim())
  return (
    <Modal open title="Line specifications" onCancel={onCancel} okText="Apply" okButtonProps={{ disabled: !valid }} onOk={() => onSave(rows.map((r) => ({ label: r.label.trim(), value: r.value.trim() })), show)} width={640}>
      <p className="muted">Copied from the catalogue. Changes apply to this quotation only.</p>
      <Space orientation="vertical" style={{ width: '100%' }}>
        {rows.map((r, i) => (
          <Space.Compact key={i} style={{ width: '100%' }}>
            <Input style={{ width: '40%' }} value={r.label} placeholder="Specification" onChange={(e) => set(i, { label: e.target.value })} />
            <Input style={{ width: '55%' }} value={r.value} placeholder="Value" onChange={(e) => set(i, { value: e.target.value })} />
            <Button danger icon={<DeleteOutlined />} onClick={() => setRows((x) => x.filter((_, j) => j !== i))} aria-label="Remove specification" />
          </Space.Compact>
        ))}
        <Button icon={<PlusOutlined />} onClick={() => setRows((x) => [...x, { label: '', value: '' }])}>Add specification</Button>
        <Space><Switch checked={show} onChange={setShow} /> Show specifications in the PDF</Space>
      </Space>
    </Modal>
  )
}

// ---- step 3: pricing & terms --------------------------------------------------------------------

function TermsStep({ form, update }: { form: FormState; update: (p: Partial<FormState>) => void }) {
  const templates = useQuery({ queryKey: ['quotation-templates'], queryFn: () => api.get<QuotationTemplate[]>('/quotation-templates') })
  const text = (key: keyof FormState, label: string, rows = 3) => (
    <Form.Item label={label}>
      <Input.TextArea rows={rows} value={(form[key] as string | undefined) ?? ''} onChange={(e) => update({ [key]: e.target.value } as Partial<FormState>)} />
    </Form.Item>
  )
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Card title="Pricing">
        <Form layout="vertical">
          <Row gutter={12}>
            <Col xs={24} md={8}>
              <Form.Item label="Supply type" extra="Decides CGST/SGST, IGST or zero-rated treatment">
                <Select value={form.supplyType} onChange={(v) => update({ supplyType: v })} options={SUPPLY_TYPES} />
              </Form.Item>
            </Col>
            <Col xs={24} md={8}>
              <Form.Item label="Document discount" extra="Applied to machines and accessories before tax">
                <Space.Compact style={{ width: '100%' }}>
                  <Select style={{ width: 110 }} value={form.documentDiscountType ?? 'NONE'} onChange={(v: DiscountType) => update({ documentDiscountType: v, documentDiscountValue: v === 'NONE' ? '' : form.documentDiscountValue })}
                    options={[{ value: 'NONE', label: 'None' }, { value: 'PERCENT', label: 'Percent' }, { value: 'FIXED', label: 'Amount' }]} />
                  <Input disabled={(form.documentDiscountType ?? 'NONE') === 'NONE'} value={form.documentDiscountValue ?? ''} inputMode="decimal" aria-label="Document discount"
                    onChange={(e) => MONEY.test(e.target.value) && update({ documentDiscountValue: e.target.value })} />
                </Space.Compact>
              </Form.Item>
            </Col>
            <Col xs={12} md={4}>
              <Form.Item label="Round off total"><Switch checked={form.roundOff ?? true} onChange={(v) => update({ roundOff: v })} /></Form.Item>
            </Col>
            <Col xs={12} md={4}>
              <Form.Item label="Currency"><Select value={form.currency} onChange={(v) => update({ currency: v })} options={['INR', 'USD', 'EUR', 'GBP', 'AED', 'CNY', 'JPY'].map((c) => ({ value: c, label: c }))} /></Form.Item>
            </Col>
            <Col xs={12} md={6}>
              <Form.Item label="Quotation date">
                <DatePicker style={{ width: '100%' }} format="DD MMM YYYY" allowClear={false} value={form.quotationDate ? dayjs(form.quotationDate) : null} onChange={(d) => d && update({ quotationDate: d.format('YYYY-MM-DD') })} />
              </Form.Item>
            </Col>
            <Col xs={12} md={6}>
              <Form.Item label="Valid until">
                <DatePicker style={{ width: '100%' }} format="DD MMM YYYY" value={form.validUntil ? dayjs(form.validUntil) : null} onChange={(d) => update({ validUntil: d ? d.format('YYYY-MM-DD') : undefined })}
                  disabledDate={(d) => !!form.quotationDate && d.isBefore(dayjs(form.quotationDate), 'day')} />
              </Form.Item>
            </Col>
            <Col xs={24} md={12}>
              <Form.Item label="PDF template">
                <Select value={form.templateCode} onChange={(v) => update({ templateCode: v })} options={(templates.data ?? []).filter((t) => t.active).map((t) => ({ value: t.code, label: t.name }))} />
              </Form.Item>
            </Col>
            <Col xs={24} md={12}><Form.Item label="Subject"><Input value={form.subject ?? ''} onChange={(e) => update({ subject: e.target.value })} placeholder="e.g. Quotation for circular knitting machines" /></Form.Item></Col>
            <Col xs={24} md={12}><Form.Item label="Customer reference"><Input value={form.reference ?? ''} onChange={(e) => update({ reference: e.target.value })} placeholder="Enquiry / RFQ number" /></Form.Item></Col>
          </Row>
        </Form>
      </Card>
      <Card title="Terms & notes">
        <Form layout="vertical">
          <Row gutter={12}>
            <Col xs={24} md={12}>{text('paymentTerms', 'Payment terms')}</Col>
            <Col xs={24} md={12}>{text('deliveryTerms', 'Delivery terms')}</Col>
            <Col xs={24} md={12}>{text('warrantyTerms', 'Warranty terms')}</Col>
            <Col xs={24} md={12}>{text('installationTerms', 'Installation terms')}</Col>
            <Col xs={24} md={12}>{text('validityTerms', 'Validity terms', 2)}</Col>
            <Col xs={24} md={12}>{text('otherConditions', 'Other conditions', 2)}</Col>
            <Col xs={24} md={12}>{text('customerNotes', 'Notes for the customer', 2)}</Col>
            <Col xs={24} md={12}>{text('internalNotes', 'Internal notes (not printed)', 2)}</Col>
          </Row>
        </Form>
      </Card>
    </Space>
  )
}
