import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Alert, Button, Form, Input } from 'antd'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api } from '../../api/client'
import type { TokenResponse } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { Field, applyServerErrors } from '../../components/form'
import { AuthShell } from './AuthShell'

const schema = z.object({
  email: z.email('Enter a valid email'),
  password: z.string().min(1, 'Password is required'),
})
type Values = z.infer<typeof schema>

export function LoginPage() {
  const { signIn } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [error, setError] = useState<string | null>(null)
  const form = useForm<Values>({ resolver: zodResolver(schema), defaultValues: { email: '', password: '' } })

  const onSubmit = form.handleSubmit(async (values) => {
    setError(null)
    try {
      const tokens = await api.post<TokenResponse>('/auth/login', { ...values, device: 'Web browser' })
      signIn(tokens)
      const from = (location.state as { from?: string } | null)?.from
      navigate(from && from !== '/login' ? from : '/', { replace: true })
    } catch (e) {
      setError(applyServerErrors(e, form.setError))
    }
  })

  return (
    <AuthShell title="Sign in" subtitle="Use your company account">
      {error && <Alert type="error" showIcon title={error} style={{ marginBottom: 16 }} />}
      <Form layout="vertical" onFinish={onSubmit} requiredMark={false}>
        <Field control={form.control} name="email" label="Email">
          {(f) => <Input {...f} autoComplete="username" size="large" />}
        </Field>
        <Field control={form.control} name="password" label="Password">
          {(f) => <Input.Password {...f} autoComplete="current-password" size="large" />}
        </Field>
        <Button type="primary" htmlType="submit" block size="large" loading={form.formState.isSubmitting}>
          Sign in
        </Button>
      </Form>
      <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: 16 }}>
        <Link to="/forgot-password">Forgot password?</Link>
        <Link to="/register">Register your company</Link>
      </div>
    </AuthShell>
  )
}
