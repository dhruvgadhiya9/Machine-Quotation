import { useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Checkbox, Col, Drawer, Input, Popconfirm, Row, Space, Table, Tag, Typography } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import type { PermissionInfo, Role } from '../../api/types'
import { Can, useAuth } from '../../auth/AuthContext'
import { ErrorState } from '../../components/common'

export function RolesPanel() {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const roles = useQuery({ queryKey: ['roles'], queryFn: () => api.get<Role[]>('/roles') })
  const [editing, setEditing] = useState<Role | 'new' | null>(null)

  const remove = useMutation({
    mutationFn: (r: Role) => api.delete(`/roles/${r.id}`),
    onSuccess: () => {
      message.success('Role deleted')
      queryClient.invalidateQueries({ queryKey: ['roles'] })
    },
    onError: (e: Error) => message.error(e.message),
  })

  if (roles.isError) return <ErrorState error={roles.error} onRetry={() => roles.refetch()} />
  return (
    <Card>
      <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 16 }}>
        <Can perm="MANAGE_ROLES">
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setEditing('new')}>New custom role</Button>
        </Can>
      </div>
      <Table<Role>
        rowKey="id"
        loading={roles.isLoading}
        dataSource={roles.data}
        pagination={false}
        columns={[
          { title: 'Role', dataIndex: 'name', render: (v, r) => <><div style={{ fontWeight: 500 }}>{v} {r.systemRole ? <Tag>System</Tag> : <Tag color="blue">Custom</Tag>}</div><div className="muted">{r.description}</div></> },
          { title: 'Permissions', dataIndex: 'permissions', render: (p: string[]) => `${p.length} permissions` },
          {
            title: '',
            key: 'actions',
            align: 'right',
            render: (_, r) => (
              <Space>
                <Button size="small" onClick={() => setEditing(r)}>{r.code === 'COMPANY_OWNER' ? 'View' : 'Edit'}</Button>
                {!r.systemRole && (
                  <Can perm="MANAGE_ROLES">
                    <Popconfirm title="Delete this role?" onConfirm={() => remove.mutate(r)}>
                      <Button size="small" danger>Delete</Button>
                    </Popconfirm>
                  </Can>
                )}
              </Space>
            ),
          },
        ]}
      />
      {editing && <RoleDrawer role={editing === 'new' ? null : editing} onClose={() => setEditing(null)} />}
    </Card>
  )
}

function RoleDrawer({ role, onClose }: { role: Role | null; onClose: () => void }) {
  const { message } = App.useApp()
  const { can } = useAuth()
  const queryClient = useQueryClient()
  const permissions = useQuery({ queryKey: ['permissions'], queryFn: () => api.get<PermissionInfo[]>('/permissions') })
  const [name, setName] = useState(role?.name ?? '')
  const [description, setDescription] = useState(role?.description ?? '')
  const [selected, setSelected] = useState<string[]>(role?.permissions ?? [])
  const [saving, setSaving] = useState(false)
  const readOnly = role?.code === 'COMPANY_OWNER' || !can('MANAGE_ROLES')

  const modules = useMemo(() => {
    const map = new Map<string, PermissionInfo[]>()
    for (const p of permissions.data ?? []) map.set(p.module, [...(map.get(p.module) ?? []), p])
    return [...map.entries()]
  }, [permissions.data])

  const save = async () => {
    if (!name.trim()) {
      message.error('Role name is required')
      return
    }
    setSaving(true)
    try {
      const body = { name: name.trim(), description: description || undefined, permissions: selected }
      if (role) await api.put(`/roles/${role.id}`, body)
      else await api.post('/roles', body)
      message.success('Role saved')
      queryClient.invalidateQueries({ queryKey: ['roles'] })
      onClose()
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Could not save role')
    } finally {
      setSaving(false)
    }
  }

  return (
    <Drawer
      open
      size={640}
      title={role ? role.name : 'New custom role'}
      onClose={onClose}
      extra={!readOnly && <Button type="primary" loading={saving} onClick={save}>Save</Button>}
    >
      <Space orientation="vertical" style={{ width: '100%' }} size="middle">
        <div>
          <Typography.Text strong>Name</Typography.Text>
          <Input value={name} onChange={(e) => setName(e.target.value)} disabled={readOnly} maxLength={100} />
        </div>
        <div>
          <Typography.Text strong>Description</Typography.Text>
          <Input value={description} onChange={(e) => setDescription(e.target.value)} disabled={readOnly} maxLength={255} />
        </div>
        {role?.code === 'COMPANY_OWNER' && <Typography.Text type="secondary">The owner role always has every permission.</Typography.Text>}
        <Checkbox.Group value={selected} onChange={(v) => setSelected(v as string[])} disabled={readOnly} style={{ width: '100%' }}>
          <Space orientation="vertical" style={{ width: '100%' }}>
            {modules.map(([module, perms]) => (
              <Card key={module} size="small" title={module.charAt(0) + module.slice(1).toLowerCase()}>
                <Row gutter={[8, 8]}>
                  {perms.map((p) => (
                    <Col xs={24} md={12} key={p.code}>
                      <Checkbox value={p.code}>
                        <span style={{ fontWeight: 500 }}>{p.code.replace(/_/g, ' ').toLowerCase()}</span>
                        <div className="muted" style={{ fontSize: 12 }}>{p.description}</div>
                      </Checkbox>
                    </Col>
                  ))}
                </Row>
              </Card>
            ))}
          </Space>
        </Checkbox.Group>
      </Space>
    </Drawer>
  )
}
