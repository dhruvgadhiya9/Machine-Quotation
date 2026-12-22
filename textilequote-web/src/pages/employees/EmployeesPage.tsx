import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Col, Form, Input, Modal, Popconfirm, Row, Select, Space, Table, Tabs } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { api, type Page } from '../../api/client'
import type { Employee, RecordStatus, Role } from '../../api/types'
import { Can, useAuth } from '../../auth/AuthContext'
import { ErrorState, PageHeader, StatusTag } from '../../components/common'
import { Field, applyServerErrors, clean } from '../../components/form'
import { formatDateTime } from '../../utils/format'
import { mobileSchema, passwordSchema } from '../../utils/validation'
import { RolesPanel } from './RolesPanel'

export function EmployeesPage() {
  const { can } = useAuth()
  return (
    <>
      <PageHeader title="Employees" subtitle="People who can sign in to your company account, and their roles" />
      <Tabs
        items={[
          { key: 'employees', label: 'Employees', children: <EmployeesPanel /> },
          ...(can('VIEW_USERS') ? [{ key: 'roles', label: 'Roles & permissions', children: <RolesPanel /> }] : []),
        ]}
      />
    </>
  )
}

function EmployeesPanel() {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<RecordStatus | undefined>()
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState<Employee | 'new' | null>(null)
  const [resetting, setResetting] = useState<Employee | null>(null)

  const list = useQuery({
    queryKey: ['users', q, status, page],
    queryFn: () => api.get<Page<Employee>>('/users', { params: { q: q || undefined, status, page, size: 20 } }),
    placeholderData: keepPreviousData,
  })

  const toggle = useMutation({
    mutationFn: (u: Employee) => api.post<Employee>(`/users/${u.id}/${u.status === 'ACTIVE' ? 'deactivate' : 'activate'}`),
    onSuccess: (u) => {
      message.success(`${u.fullName} is now ${u.status.toLowerCase()}`)
      queryClient.invalidateQueries({ queryKey: ['users'] })
    },
    onError: (e: Error) => message.error(e.message),
  })

  return (
    <Card>
      <Space wrap style={{ marginBottom: 16, width: '100%', justifyContent: 'space-between' }}>
        <Space wrap>
          <Input.Search placeholder="Search name, email, mobile" allowClear onSearch={(v) => { setQ(v); setPage(0) }} style={{ width: 280 }} />
          <Select
            placeholder="Status"
            allowClear
            style={{ width: 140 }}
            value={status}
            onChange={(v) => { setStatus(v); setPage(0) }}
            options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'INACTIVE', label: 'Inactive' }]}
          />
        </Space>
        <Can perm="CREATE_USERS">
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setEditing('new')}>Add employee</Button>
        </Can>
      </Space>
      {list.isError ? (
        <ErrorState error={list.error} onRetry={() => list.refetch()} />
      ) : (
        <Table<Employee>
          rowKey="id"
          loading={list.isFetching}
          dataSource={list.data?.content}
          scroll={{ x: 800 }}
          pagination={{ current: page + 1, pageSize: 20, total: list.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false }}
          columns={[
            { title: 'Name', dataIndex: 'fullName', render: (v, r) => <><div style={{ fontWeight: 500 }}>{v}</div><div className="muted">{r.designation}</div></> },
            { title: 'Email', dataIndex: 'email' },
            { title: 'Mobile', dataIndex: 'mobile' },
            { title: 'Role', dataIndex: 'roleName' },
            { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
            { title: 'Last sign-in', dataIndex: 'lastLoginAt', render: formatDateTime },
            {
              title: '',
              key: 'actions',
              align: 'right',
              render: (_, u) => (
                <Space>
                  <Can perm="UPDATE_USERS">
                    <Button size="small" onClick={() => setEditing(u)}>Edit</Button>
                    <Button size="small" onClick={() => setResetting(u)}>Set password</Button>
                  </Can>
                  <Can perm="DEACTIVATE_USERS">
                    <Popconfirm
                      title={u.status === 'ACTIVE' ? 'Deactivate this employee?' : 'Activate this employee?'}
                      description={u.status === 'ACTIVE' ? 'They will be signed out on all devices.' : undefined}
                      onConfirm={() => toggle.mutate(u)}
                    >
                      <Button size="small" danger={u.status === 'ACTIVE'}>{u.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</Button>
                    </Popconfirm>
                  </Can>
                </Space>
              ),
            },
          ]}
        />
      )}
      {editing && <EmployeeModal employee={editing === 'new' ? null : editing} onClose={() => setEditing(null)} />}
      {resetting && <SetPasswordModal employee={resetting} onClose={() => setResetting(null)} />}
    </Card>
  )
}

const employeeSchema = z.object({
  fullName: z.string().trim().min(1, 'Name is required').max(150),
  email: z.email('Enter a valid email'),
  mobile: mobileSchema,
  designation: z.string().max(100).optional(),
  roleId: z.number({ error: 'Select a role' }),
  password: z.string().optional(),
})
type EmployeeValues = z.infer<typeof employeeSchema>

function EmployeeModal({ employee, onClose }: { employee: Employee | null; onClose: () => void }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const roles = useQuery({ queryKey: ['roles'], queryFn: () => api.get<Role[]>('/roles') })
  const isNew = !employee
  const form = useForm<EmployeeValues>({
    resolver: zodResolver(
      isNew ? employeeSchema.extend({ password: passwordSchema }) : employeeSchema,
    ),
    defaultValues: {
      fullName: employee?.fullName ?? '',
      email: employee?.email ?? '',
      mobile: employee?.mobile ?? '',
      designation: employee?.designation ?? '',
      roleId: employee?.roleId,
      password: '',
    },
  })

  const onSubmit = form.handleSubmit(async (values) => {
    try {
      if (isNew) await api.post('/users', clean(values))
      else await api.put(`/users/${employee.id}`, clean({ fullName: values.fullName, mobile: values.mobile, designation: values.designation, roleId: values.roleId }))
      message.success(isNew ? 'Employee added' : 'Employee updated')
      queryClient.invalidateQueries({ queryKey: ['users'] })
      onClose()
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
    }
  })

  return (
    <Modal open title={isNew ? 'Add employee' : `Edit ${employee.fullName}`} onCancel={onClose} onOk={onSubmit} okText="Save" confirmLoading={form.formState.isSubmitting} destroyOnHidden>
      <Form layout="vertical">
        <Row gutter={12}>
          <Col span={24}>
            <Field control={form.control} name="fullName" label="Full name" required>{(f) => <Input {...f} />}</Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="email" label="Email" required>{(f) => <Input {...f} disabled={!isNew} />}</Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="mobile" label="Mobile">{(f) => <Input {...f} />}</Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="designation" label="Designation">{(f) => <Input {...f} />}</Field>
          </Col>
          <Col xs={24} md={12}>
            <Field control={form.control} name="roleId" label="Role" required>
              {(f) => <Select {...f} loading={roles.isLoading} options={roles.data?.map((r) => ({ value: r.id, label: r.name }))} />}
            </Field>
          </Col>
          {isNew && (
            <Col span={24}>
              <Field control={form.control} name="password" label="Initial password" required extra="Share it with the employee securely; they can change it after signing in.">
                {(f) => <Input.Password {...f} autoComplete="new-password" />}
              </Field>
            </Col>
          )}
        </Row>
      </Form>
    </Modal>
  )
}

function SetPasswordModal({ employee, onClose }: { employee: Employee; onClose: () => void }) {
  const { message } = App.useApp()
  const form = useForm<{ password: string }>({ resolver: zodResolver(z.object({ password: passwordSchema })), defaultValues: { password: '' } })
  const onSubmit = form.handleSubmit(async (values) => {
    try {
      await api.post(`/users/${employee.id}/reset-password`, values)
      message.success('Password updated. The employee was signed out on all devices.')
      onClose()
    } catch (e) {
      message.error(applyServerErrors(e, form.setError))
    }
  })
  return (
    <Modal open title={`Set password for ${employee.fullName}`} onCancel={onClose} onOk={onSubmit} okText="Update password" confirmLoading={form.formState.isSubmitting} destroyOnHidden>
      <Form layout="vertical">
        <Field control={form.control} name="password" label="New password">{(f) => <Input.Password {...f} autoComplete="new-password" />}</Field>
      </Form>
    </Modal>
  )
}
