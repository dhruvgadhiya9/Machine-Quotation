import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Alert, Button, Col, Divider, Form, Input, Row, Select } from 'antd'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api } from '../../api/client'
import type { TokenResponse } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Field, applyServerErrors, clean } from '../../components/form'
import { INDIAN_STATES } from '../../utils/format'
import { gstinSchema, mobileSchema, passwordSchema } from '../../utils/validation'
import { AuthShell } from './AuthShell'

const schema = z
  .object({
    companyName: z.string().trim().min(1, 'Company name is required').max(200),
    gstin: gstinSchema,
    stateCode: z.string().optional(),
    city: z.string().max(100).optional(),
    ownerName: z.string().trim().min(1, 'Your name is required').max(150),
    email: z.email('Enter a valid email'),
    mobile: mobileSchema,
    password: passwordSchema,
    confirmPassword: z.string(),
  })
  .refine((v) => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })
type Values = z.infer<typeof schema>

export function RegisterPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { companyName: '', gstin: '', stateCode: undefined, city: '', ownerName: '', email: '', mobile: '', password: '', confirmPassword: '' },
  })

  const onSubmit = form.handleSubmit(async ({ confirmPassword: _ignored, ...values }) => {
    setError(null)
    try {
      const state = INDIAN_STATES.find((s) => s.code === values.stateCode)?.name
      const tokens = await api.post<TokenResponse>('/auth/register', clean({ ...values, state, gstin: values.gstin?.toUpperCase() }))
      signIn(tokens)
      navigate('/settings', { replace: true })
    } catch (e) {
      setError(applyServerErrors(e, form.setError))
    }
  })

  return (
    <AuthShell title="Register your company" subtitle="Create your company account. You will be its owner." wide>
      {error && <Alert type="error" showIcon title={error} style={{ marginBottom: 16 }} />}
      <Form layout="vertical" onFinish={onSubmit}>
        <Row gutter={16}>
          <Col xs={24}>
            <Field control={form.control} name="companyName" label="Company name" required>
              {(f) => <Input {...f} />}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="gstin" label="GSTIN" extra="Optional. Used for GST calculation.">
              {(f) => <Input {...f} maxLength={15} style={{ textTransform: 'uppercase' }} />}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="stateCode" label="State">
              {(f) => (
                <Select
                  {...f}
                  showSearch={{ optionFilterProp: 'label' }}
                  allowClear
                  options={INDIAN_STATES.map((s) => ({ value: s.code, label: `${s.name} (${s.code})` }))}
                />
              )}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="city" label="City">
              {(f) => <Input {...f} />}
            </Field>
          </Col>
        </Row>
        <Divider titlePlacement="start" plain>Owner account</Divider>
        <Row gutter={16}>
          <Col xs={24} md={12}>
            <Field control={form.control} name="ownerName" label="Your name" required>
              {(f) => <Input {...f} />}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="mobile" label="Mobile">
              {(f) => <Input {...f} />}
            </Field>
          </Col>
          <Col xs={24}>
            <Field control={form.control} name="email" label="Email (used to sign in)" required>
              {(f) => <Input {...f} autoComplete="username" />}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="password" label="Password" required>
              {(f) => <Input.Password {...f} autoComplete="new-password" />}
            </Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="confirmPassword" label="Confirm password" required>
              {(f) => <Input.Password {...f} autoComplete="new-password" />}
            </Field>
          </Col>
        </Row>
        <Button type="primary" htmlType="submit" block size="large" loading={form.formState.isSubmitting}>
          Create company account
        </Button>
      </Form>
      <div style={{ marginTop: 16, textAlign: 'center' }}>
        Already registered? <Link to="/login">Sign in</Link>
      </div>
    </AuthShell>
  )
}
