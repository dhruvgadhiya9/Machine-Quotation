import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { Alert, App, Button, Form, Input, Result } from 'antd'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api } from '../../api/client'
import { Field, applyServerErrors } from '../../components/form'
import { passwordSchema } from '../../utils/validation'
import { AuthShell } from './AuthShell'

const forgotSchema = z.object({ email: z.email('Enter a valid email') })

export function ForgotPasswordPage() {
  const [sent, setSent] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const form = useForm<z.infer<typeof forgotSchema>>({ resolver: zodResolver(forgotSchema), defaultValues: { email: '' } })

  const onSubmit = form.handleSubmit(async (values) => {
    setError(null)
    try {
      await api.post('/auth/forgot-password', values)
      setSent(true)
    } catch (e) {
      setError(applyServerErrors(e, form.setError))
    }
  })

  if (sent) {
    return (
      <AuthShell title="Check your email">
        <Result
          status="success"
          title="Reset link sent"
          subTitle="If an account exists for this email, you will receive a link to set a new password. It expires in 30 minutes."
          extra={<Link to="/login">Back to sign in</Link>}
        />
      </AuthShell>
    )
  }
  return (
    <AuthShell title="Forgot password" subtitle="We will email you a link to set a new password.">
      {error && <Alert type="error" showIcon title={error} style={{ marginBottom: 16 }} />}
      <Form layout="vertical" onFinish={onSubmit}>
        <Field control={form.control} name="email" label="Email">
          {(f) => <Input {...f} size="large" />}
        </Field>
        <Button type="primary" htmlType="submit" block size="large" loading={form.formState.isSubmitting}>
          Send reset link
        </Button>
      </Form>
      <div style={{ marginTop: 16 }}><Link to="/login">Back to sign in</Link></div>
    </AuthShell>
  )
}

const resetSchema = z
  .object({ password: passwordSchema, confirmPassword: z.string() })
  .refine((v) => v.password === v.confirmPassword, { path: ['confirmPassword'], message: 'Passwords do not match' })

export function ResetPasswordPage() {
  const [params] = useSearchParams()
  const navigate = useNavigate()
  const { message } = App.useApp()
  const token = params.get('token') ?? ''
  const [error, setError] = useState<string | null>(null)
  const form = useForm<z.infer<typeof resetSchema>>({ resolver: zodResolver(resetSchema), defaultValues: { password: '', confirmPassword: '' } })

  const onSubmit = form.handleSubmit(async (values) => {
    setError(null)
    try {
      await api.post('/auth/reset-password', { token, password: values.password })
      message.success('Password updated. Please sign in.')
      navigate('/login', { replace: true })
    } catch (e) {
      setError(applyServerErrors(e, form.setError))
    }
  })

  if (!token) {
    return (
      <AuthShell title="Reset password">
        <Result status="warning" title="Invalid link" subTitle="Open the link from the email again." extra={<Link to="/forgot-password">Request a new link</Link>} />
      </AuthShell>
    )
  }
  return (
    <AuthShell title="Set a new password">
      {error && <Alert type="error" showIcon title={error} style={{ marginBottom: 16 }} />}
      <Form layout="vertical" onFinish={onSubmit}>
        <Field control={form.control} name="password" label="New password">
          {(f) => <Input.Password {...f} autoComplete="new-password" />}
        </Field>
        <Field control={form.control} name="confirmPassword" label="Confirm new password">
          {(f) => <Input.Password {...f} autoComplete="new-password" />}
        </Field>
        <Button type="primary" htmlType="submit" block loading={form.formState.isSubmitting}>Update password</Button>
      </Form>
    </AuthShell>
  )
}
