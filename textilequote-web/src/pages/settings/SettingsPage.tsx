import { TaxRatesPanel } from '../catalogue/AccessoriesPage'
import { useEffect, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Col, Divider, Form, Image, Input, InputNumber, Row, Select, Space, Switch, Tabs, Upload } from 'antd'
import { UploadOutlined } from '@ant-design/icons'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api } from '../../api/client'
import type { CompanyProfile, CompanySettings } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ErrorState, Loading, PageHeader } from '../../components/common'
import { Field, applyServerErrors, clean } from '../../components/form'
import { INDIAN_STATES } from '../../utils/format'
import { gstinSchema, ifscSchema, mobileSchema, optionalEmail, panSchema } from '../../utils/validation'

export function SettingsPage() {
  return (
    <>
      <PageHeader title="Settings" subtitle="Company profile, branding and quotation preferences" />
      <Tabs
        items={[
          { key: 'company', label: 'Company profile', children: <CompanyProfileTab /> },
          { key: 'quotation', label: 'Quotation settings', children: <QuotationSettingsTab /> },
          { key: 'tax', label: 'GST rates', children: <TaxRatesPanel /> },
        ]}
      />
    </>
  )
}

const companySchema = z.object({
  name: z.string().trim().min(1, 'Company name is required').max(200),
  registeredAddress: z.string().max(2000).optional(),
  officeAddress: z.string().max(2000).optional(),
  gstin: gstinSchema,
  pan: panSchema,
  email: optionalEmail,
  mobile: mobileSchema,
  website: z.string().max(255).optional(),
  city: z.string().max(100).optional(),
  pincode: z.string().max(12).optional(),
  stateCode: z.string().optional(),
  country: z.string().min(1),
  countryCode: z.string().regex(/^[A-Z]{2}$/),
  defaultCurrency: z.string().regex(/^[A-Z]{3}$/),
  bankName: z.string().max(150).optional(),
  accountHolder: z.string().max(150).optional(),
  accountNumber: z.string().max(40).optional(),
  ifsc: ifscSchema,
  bankBranch: z.string().max(150).optional(),
  upiId: z.string().max(100).optional(),
  authorizedSignatory: z.string().max(150).optional(),
  signatoryDesignation: z.string().max(100).optional(),
})
type CompanyValues = z.infer<typeof companySchema>

function CompanyProfileTab() {
  const { message } = App.useApp()
  const { can, refreshUser } = useAuth()
  const queryClient = useQueryClient()
  const editable = can('UPDATE_COMPANY')
  const profile = useQuery({ queryKey: ['company'], queryFn: () => api.get<CompanyProfile>('/company') })
  const form = useForm<CompanyValues>({ resolver: zodResolver(companySchema) })

  useEffect(() => {
    if (profile.data) {
      const { id: _id, version: _v, logoFileId: _l, logoUrl: _lu, signatureFileId: _s, signatureUrl: _su, sealFileId: _se, sealUrl: _seu, state: _st, ...rest } = profile.data
      form.reset(Object.fromEntries(Object.entries(rest).map(([k, v]) => [k, v ?? ''])) as CompanyValues)
    }
  }, [profile.data, form])

  if (profile.isLoading) return <Loading />
  if (profile.isError) return <ErrorState error={profile.error} onRetry={() => profile.refetch()} />
  const data = profile.data!

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      const state = INDIAN_STATES.find((s) => s.code === values.stateCode)?.name
      const updated = await api.put<CompanyProfile>('/company', { ...clean(values), state, version: data.version })
      queryClient.setQueryData(['company'], updated)
      await refreshUser()
      message.success('Company profile saved')
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
      if ((e as { status?: number }).status === 409) profile.refetch()
    }
  })

  const text = (name: keyof CompanyValues, label: string, props: Record<string, unknown> = {}) => (
    <Field control={form.control} name={name} label={label}>{(f) => <Input {...f} disabled={!editable} {...props} />}</Field>
  )

  return (
    <Row gutter={[16, 16]}>
      <Col xs={24} xl={16}>
        <Card title="Company details">
          <Form layout="vertical" onFinish={onSubmit}>
            <Row gutter={12}>
              <Col span={24}>{text('name', 'Company name')}</Col>
              <Col xs={24} md={12}>{text('gstin', 'GSTIN', { maxLength: 15 })}</Col>
              <Col xs={24} md={12}>{text('pan', 'PAN', { maxLength: 10 })}</Col>
              <Col xs={24} md={12}>
                <Field control={form.control} name="registeredAddress" label="Registered address">{(f) => <Input.TextArea {...f} rows={3} disabled={!editable} />}</Field>
              </Col>
              <Col xs={24} md={12}>
                <Field control={form.control} name="officeAddress" label="Office address">{(f) => <Input.TextArea {...f} rows={3} disabled={!editable} />}</Field>
              </Col>
              <Col xs={24} md={8}>{text('city', 'City')}</Col>
              <Col xs={24} md={8}>
                <Field control={form.control} name="stateCode" label="State (GST state code)">
                  {(f) => <Select {...f} disabled={!editable} allowClear showSearch={{ optionFilterProp: 'label' }} options={INDIAN_STATES.map((s) => ({ value: s.code, label: `${s.name} (${s.code})` }))} />}
                </Field>
              </Col>
              <Col xs={24} md={8}>{text('pincode', 'PIN code')}</Col>
              <Col xs={24} md={8}>{text('country', 'Country')}</Col>
              <Col xs={12} md={8}>{text('countryCode', 'Country code', { maxLength: 2 })}</Col>
              <Col xs={12} md={8}>{text('defaultCurrency', 'Default currency', { maxLength: 3 })}</Col>
              <Col xs={24} md={8}>{text('email', 'Email')}</Col>
              <Col xs={24} md={8}>{text('mobile', 'Mobile')}</Col>
              <Col xs={24} md={8}>{text('website', 'Website')}</Col>
            </Row>
            <Divider titlePlacement="start" plain>Bank details (printed on quotations)</Divider>
            <Row gutter={12}>
              <Col xs={24} md={12}>{text('bankName', 'Bank name')}</Col>
              <Col xs={24} md={12}>{text('accountHolder', 'Account holder')}</Col>
              <Col xs={24} md={8}>{text('accountNumber', 'Account number')}</Col>
              <Col xs={24} md={8}>{text('ifsc', 'IFSC', { maxLength: 11 })}</Col>
              <Col xs={24} md={8}>{text('bankBranch', 'Branch')}</Col>
              <Col xs={24} md={12}>{text('upiId', 'UPI ID')}</Col>
            </Row>
            <Divider titlePlacement="start" plain>Signatory</Divider>
            <Row gutter={12}>
              <Col xs={24} md={12}>{text('authorizedSignatory', 'Authorized signatory')}</Col>
              <Col xs={24} md={12}>{text('signatoryDesignation', 'Designation')}</Col>
            </Row>
            {editable && <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>Save company profile</Button>}
          </Form>
        </Card>
      </Col>
      <Col xs={24} xl={8}>
        <Card title="Branding">
          <Space orientation="vertical" style={{ width: '100%' }} size="large">
            <BrandingAsset asset="logo" label="Company logo" url={data.logoUrl} editable={editable} />
            <BrandingAsset asset="signature" label="Authorized signature" url={data.signatureUrl} editable={editable} />
            <BrandingAsset asset="seal" label="Company seal" url={data.sealUrl} editable={editable} />
          </Space>
          <div className="muted" style={{ marginTop: 12, fontSize: 12 }}>
            PNG, JPG or WEBP up to 5 MB. Replacing an image does not change quotations that were already issued.
          </div>
        </Card>
      </Col>
    </Row>
  )
}

function BrandingAsset({ asset, label, url, editable }: { asset: string; label: string; url?: string; editable: boolean }) {
  const { message, modal } = App.useApp()
  const queryClient = useQueryClient()
  const [busy, setBusy] = useState(false)

  const upload = async (file: File) => {
    setBusy(true)
    try {
      const form = new FormData()
      form.append('file', file)
      queryClient.setQueryData(['company'], await api.upload<CompanyProfile>(`/company/branding/${asset}`, form))
      message.success(`${label} uploaded`)
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Upload failed')
    } finally {
      setBusy(false)
    }
    return false
  }

  const remove = () =>
    modal.confirm({
      title: `Remove ${label.toLowerCase()}?`,
      onOk: async () => queryClient.setQueryData(['company'], await api.delete<CompanyProfile>(`/company/branding/${asset}`)),
    })

  return (
    <div>
      <div style={{ fontWeight: 500, marginBottom: 8 }}>{label}</div>
      <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
        <div style={{ width: 120, height: 80, border: '1px dashed #cbd5e1', borderRadius: 6, display: 'grid', placeItems: 'center', background: '#f8fafc', overflow: 'hidden' }}>
          {url ? <Image src={url} alt={label} style={{ maxWidth: 116, maxHeight: 76, objectFit: 'contain' }} /> : <span className="muted">None</span>}
        </div>
        {editable && (
          <Space orientation="vertical">
            <Upload accept=".png,.jpg,.jpeg,.webp" showUploadList={false} beforeUpload={upload}>
              <Button icon={<UploadOutlined />} loading={busy}>{url ? 'Replace' : 'Upload'}</Button>
            </Upload>
            {url && <Button type="link" danger size="small" onClick={remove}>Remove</Button>}
          </Space>
        )}
      </div>
    </div>
  )
}

const settingsSchema = z.object({
  quotationPrefix: z.string().regex(/^[A-Z0-9]{1,10}$/, '1-10 uppercase letters or digits'),
  quotationStartSequence: z.number().int().min(1),
  quotationSequenceDigits: z.number().int().min(3).max(8),
  defaultValidityDays: z.number().int().min(1).max(365),
  approvalRequired: z.boolean(),
  roundOffEnabled: z.boolean(),
  defaultTemplateCode: z.enum(['STANDARD_QUOTATION', 'DETAILED_TECHNICAL_QUOTATION', 'EXPORT_QUOTATION']),
  defaultPaymentTerms: z.string().max(4000).optional(),
  defaultDeliveryTerms: z.string().max(4000).optional(),
  defaultWarrantyTerms: z.string().max(4000).optional(),
  defaultInstallationTerms: z.string().max(4000).optional(),
  defaultOtherConditions: z.string().max(4000).optional(),
})
type SettingsValues = z.infer<typeof settingsSchema>

export const TEMPLATE_OPTIONS = [
  { value: 'STANDARD_QUOTATION', label: 'Standard quotation' },
  { value: 'DETAILED_TECHNICAL_QUOTATION', label: 'Detailed technical quotation' },
  { value: 'EXPORT_QUOTATION', label: 'Export quotation' },
]

function QuotationSettingsTab() {
  const { message } = App.useApp()
  const { can } = useAuth()
  const queryClient = useQueryClient()
  const editable = can('MANAGE_SETTINGS')
  const settings = useQuery({ queryKey: ['company-settings'], queryFn: () => api.get<CompanySettings>('/company/settings') })
  const form = useForm<SettingsValues>({ resolver: zodResolver(settingsSchema) })

  useEffect(() => {
    if (settings.data) {
      const { version: _v, ...rest } = settings.data
      form.reset({ ...rest, defaultPaymentTerms: rest.defaultPaymentTerms ?? '', defaultDeliveryTerms: rest.defaultDeliveryTerms ?? '', defaultWarrantyTerms: rest.defaultWarrantyTerms ?? '', defaultInstallationTerms: rest.defaultInstallationTerms ?? '', defaultOtherConditions: rest.defaultOtherConditions ?? '' })
    }
  }, [settings.data, form])

  if (settings.isLoading) return <Loading />
  if (settings.isError) return <ErrorState error={settings.error} onRetry={() => settings.refetch()} />

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      const updated = await api.put<CompanySettings>('/company/settings', { ...values, version: settings.data!.version })
      queryClient.setQueryData(['company-settings'], updated)
      message.success('Quotation settings saved')
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
      if ((e as { status?: number }).status === 409) settings.refetch()
    }
  })

  const prefix = form.watch('quotationPrefix')
  const digits = form.watch('quotationSequenceDigits') ?? 4
  const start = form.watch('quotationStartSequence') ?? 1
  const textArea = (name: keyof SettingsValues, label: string) => (
    <Field control={form.control} name={name} label={label}>{(f) => <Input.TextArea {...f} rows={3} disabled={!editable} />}</Field>
  )

  return (
    <Card>
      <Form layout="vertical" onFinish={onSubmit}>
        <Row gutter={16}>
          <Col xs={24} md={6}>
            <Field control={form.control} name="quotationPrefix" label="Number prefix">{(f) => <Input {...f} disabled={!editable} maxLength={10} />}</Field>
          </Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="quotationStartSequence" label="Starting number" extra="Used for the first quotation of each year">{(f) => <InputNumber {...f} min={1} style={{ width: '100%' }} disabled={!editable} />}</Field>
          </Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="quotationSequenceDigits" label="Digits">{(f) => <InputNumber {...f} min={3} max={8} style={{ width: '100%' }} disabled={!editable} />}</Field>
          </Col>
          <Col xs={24} md={6}>
            <Form.Item label="Example">
              <Input readOnly value={`${prefix ?? 'QT'}-${new Date().getFullYear()}-${String(start).padStart(digits, '0')}`} />
            </Form.Item>
          </Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="defaultValidityDays" label="Default validity (days)">{(f) => <InputNumber {...f} min={1} max={365} style={{ width: '100%' }} disabled={!editable} />}</Field>
          </Col>
          <Col xs={24} md={6}>
            <Field control={form.control} name="defaultTemplateCode" label="Default PDF template">{(f) => <Select {...f} options={TEMPLATE_OPTIONS} disabled={!editable} />}</Field>
          </Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="approvalRequired" label="Approval required before issue" extra="Approvers can still issue directly">
              {(f) => <Switch checked={f.value as unknown as boolean} onChange={f.onChange} disabled={!editable} />}
            </Field>
          </Col>
          <Col xs={12} md={6}>
            <Field control={form.control} name="roundOffEnabled" label="Round grand total to rupee">
              {(f) => <Switch checked={f.value as unknown as boolean} onChange={f.onChange} disabled={!editable} />}
            </Field>
          </Col>
        </Row>
        <Divider titlePlacement="start" plain>Default commercial terms</Divider>
        <Row gutter={16}>
          <Col xs={24} md={12}>{textArea('defaultPaymentTerms', 'Payment terms')}</Col>
          <Col xs={24} md={12}>{textArea('defaultDeliveryTerms', 'Delivery terms')}</Col>
          <Col xs={24} md={12}>{textArea('defaultWarrantyTerms', 'Warranty terms')}</Col>
          <Col xs={24} md={12}>{textArea('defaultInstallationTerms', 'Installation terms')}</Col>
          <Col xs={24}>{textArea('defaultOtherConditions', 'Other conditions')}</Col>
        </Row>
        {editable && <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>Save settings</Button>}
      </Form>
    </Card>
  )
}
