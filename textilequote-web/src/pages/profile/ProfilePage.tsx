import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Col, Descriptions, Form, Input, Popconfirm, Row, Table, Tag } from 'antd'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api } from '../../api/client'
import type { SessionInfo } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { PageHeader } from '../../components/common'
import { Field, applyServerErrors } from '../../components/form'
import { formatDateTime } from '../../utils/format'
import { passwordSchema } from '../../utils/validation'

const schema = z
  .object({ currentPassword: z.string().min(1, 'Required'), newPassword: passwordSchema, confirm: z.string() })
  .refine((v) => v.newPassword === v.confirm, { path: ['confirm'], message: 'Passwords do not match' })

export function ProfilePage() {
  const { user } = useAuth()
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const sessions = useQuery({ queryKey: ['sessions'], queryFn: () => api.get<SessionInfo[]>('/auth/sessions') })
  const form = useForm<z.infer<typeof schema>>({ resolver: zodResolver(schema), defaultValues: { currentPassword: '', newPassword: '', confirm: '' } })

  const revoke = useMutation({
    mutationFn: (id: number) => api.delete(`/auth/sessions/${id}`),
    onSuccess: () => {
      message.success('Session signed out')
      queryClient.invalidateQueries({ queryKey: ['sessions'] })
    },
    onError: (e: Error) => message.error(e.message),
  })

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      await api.post('/auth/change-password', { currentPassword: values.currentPassword, newPassword: values.newPassword })
      message.success('Password changed. Other devices were signed out.')
      form.reset()
      queryClient.invalidateQueries({ queryKey: ['sessions'] })
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
    }
  })

  return (
    <>
      <PageHeader title="My profile" />
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card title="Account">
            <Descriptions column={1} size="small">
              <Descriptions.Item label="Name">{user?.fullName}</Descriptions.Item>
              <Descriptions.Item label="Email">{user?.email}</Descriptions.Item>
              <Descriptions.Item label="Role">{user?.roleName}</Descriptions.Item>
              <Descriptions.Item label="Company">{user?.company.name}</Descriptions.Item>
            </Descriptions>
          </Card>
        </Col>
        <Col xs={24} lg={12}>
          <Card title="Change password">
            <Form layout="vertical" onFinish={onSubmit}>
              <Field control={form.control} name="currentPassword" label="Current password">{(f) => <Input.Password {...f} autoComplete="current-password" />}</Field>
              <Field control={form.control} name="newPassword" label="New password">{(f) => <Input.Password {...f} autoComplete="new-password" />}</Field>
              <Field control={form.control} name="confirm" label="Confirm new password">{(f) => <Input.Password {...f} autoComplete="new-password" />}</Field>
              <Button type="primary" htmlType="submit" loading={form.formState.isSubmitting}>Change password</Button>
            </Form>
          </Card>
        </Col>
        <Col span={24}>
          <Card title="Active sessions">
            <Table<SessionInfo>
              rowKey="id"
              loading={sessions.isLoading}
              dataSource={sessions.data}
              pagination={false}
              scroll={{ x: 700 }}
              columns={[
                { title: 'Device', dataIndex: 'deviceInfo', render: (v, s) => <>{v ?? 'Unknown device'} {s.current && <Tag color="green">This device</Tag>}</> },
                { title: 'IP address', dataIndex: 'ipAddress' },
                { title: 'Signed in', dataIndex: 'createdAt', render: formatDateTime },
                { title: 'Last active', dataIndex: 'lastUsedAt', render: formatDateTime },
                {
                  title: '',
                  key: 'a',
                  align: 'right',
                  render: (_, s) =>
                    !s.current && (
                      <Popconfirm title="Sign out this session?" onConfirm={() => revoke.mutate(s.id)}>
                        <Button size="small" danger>Sign out</Button>
                      </Popconfirm>
                    ),
                },
              ]}
            />
          </Card>
        </Col>
      </Row>
    </>
  )
}
