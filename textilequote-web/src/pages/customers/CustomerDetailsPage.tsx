import { useState, type ReactNode } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { App, Button, Card, Checkbox, Col, Descriptions, Form, Input, List, Modal, Popconfirm, Row, Space, Tabs, Tag } from 'antd'
import { EditOutlined, PlusOutlined } from '@ant-design/icons'
import { api } from '../../api/client'
import type { Customer, CustomerAddress, CustomerContact } from '../../api/types'
import { Can, useAuth } from '../../auth/AuthContext'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { formatDateTime } from '../../utils/format'
import { AddressForm } from './CustomerForm'
import { CustomerQuotationsTab } from './CustomerQuotationsTab'

export function CustomerDetailsPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { message } = App.useApp()
  const { can } = useAuth()
  const queryClient = useQueryClient()
  const customer = useQuery({ queryKey: ['customer', id], queryFn: () => api.get<Customer>(`/customers/${id}`) })
  const [contactModal, setContactModal] = useState<CustomerContact | 'new' | null>(null)
  const [addressModal, setAddressModal] = useState<CustomerAddress | 'new' | null>(null)

  if (customer.isLoading) return <Loading />
  if (customer.isError) return <ErrorState error={customer.error} onRetry={() => customer.refetch()} />
  const c = customer.data!
  const update = (next: Customer) => {
    queryClient.setQueryData(['customer', id], next)
    queryClient.invalidateQueries({ queryKey: ['customers'] })
  }
  const run = async (fn: () => Promise<Customer>, success: string) => {
    try {
      update(await fn())
      message.success(success)
      return true
    } catch (e) {
      message.error(e instanceof Error ? e.message : 'Request failed')
      return false
    }
  }

  const tabs: { key: string; label: string; children: ReactNode }[] = [
    {
      key: 'overview',
      label: 'Overview',
      children: (
        <Card>
          <Descriptions column={{ xs: 1, md: 2, xl: 3 }} size="small">
            <Descriptions.Item label="Customer code">{c.customerCode}</Descriptions.Item>
            <Descriptions.Item label="Type">{c.customerType}</Descriptions.Item>
            <Descriptions.Item label="Contact person">{c.contactPerson}</Descriptions.Item>
            <Descriptions.Item label="Mobile">{c.mobile}</Descriptions.Item>
            <Descriptions.Item label="Alternate mobile">{c.alternateMobile}</Descriptions.Item>
            <Descriptions.Item label="Email">{c.email}</Descriptions.Item>
            <Descriptions.Item label="GSTIN">{c.gstin}</Descriptions.Item>
            <Descriptions.Item label="PAN">{c.pan}</Descriptions.Item>
            <Descriptions.Item label="State">{c.state}{c.stateCode && ` (${c.stateCode})`}</Descriptions.Item>
            <Descriptions.Item label="City">{c.city}</Descriptions.Item>
            <Descriptions.Item label="PIN code">{c.pincode}</Descriptions.Item>
            <Descriptions.Item label="Country">{c.country}</Descriptions.Item>
            <Descriptions.Item label="Updated">{formatDateTime(c.updatedAt)}</Descriptions.Item>
            <Descriptions.Item label="Notes" span={3}>{c.notes}</Descriptions.Item>
          </Descriptions>
        </Card>
      ),
    },
    {
      key: 'contacts',
      label: `Contacts (${c.contacts.length})`,
      children: (
        <Card extra={<Can perm="UPDATE_CUSTOMERS"><Button icon={<PlusOutlined />} onClick={() => setContactModal('new')}>Add contact</Button></Can>}>
          <List
            dataSource={c.contacts}
            locale={{ emptyText: 'No contacts yet' }}
            renderItem={(ct) => (
              <List.Item
                actions={can('UPDATE_CUSTOMERS') ? [
                  <Button key="e" size="small" onClick={() => setContactModal(ct)}>Edit</Button>,
                  <Popconfirm key="d" title="Remove this contact?" onConfirm={() => run(() => api.delete<Customer>(`/customers/${c.id}/contacts/${ct.id}`), 'Contact removed')}>
                    <Button size="small" danger>Remove</Button>
                  </Popconfirm>,
                ] : []}
              >
                <List.Item.Meta
                  title={<>{ct.name} {ct.primary && <Tag color="blue">Primary</Tag>}</>}
                  description={[ct.designation, ct.mobile, ct.email].filter(Boolean).join(' · ')}
                />
              </List.Item>
            )}
          />
        </Card>
      ),
    },
    {
      key: 'addresses',
      label: `Addresses (${c.addresses.length})`,
      children: (
        <Card extra={<Can perm="UPDATE_CUSTOMERS"><Button icon={<PlusOutlined />} onClick={() => setAddressModal('new')}>Add address</Button></Can>}>
          <Row gutter={[16, 16]}>
            {c.addresses.map((a) => (
              <Col xs={24} md={12} xl={8} key={a.id}>
                <Card
                  size="small"
                  title={<>{a.addressType === 'BILLING' ? 'Billing' : 'Shipping'}{a.label && ` · ${a.label}`} {a.defaultAddress && <Tag color="green">Default</Tag>}</>}
                  extra={can('UPDATE_CUSTOMERS') && (
                    <Space>
                      <Button type="text" size="small" icon={<EditOutlined />} onClick={() => setAddressModal(a)} aria-label="Edit address" />
                      <Popconfirm title="Remove this address?" onConfirm={() => run(() => api.delete<Customer>(`/customers/${c.id}/addresses/${a.id}`), 'Address removed')}>
                        <Button type="text" size="small" danger>Remove</Button>
                      </Popconfirm>
                    </Space>
                  )}
                >
                  {a.formatted}
                  {a.stateCode && <div className="muted">State code {a.stateCode}</div>}
                </Card>
              </Col>
            ))}
            {c.addresses.length === 0 && <Col span={24}><span className="muted">No addresses yet</span></Col>}
          </Row>
        </Card>
      ),
    },
  ]
  if (can('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS')) {
    tabs.push({ key: 'quotations', label: 'Quotations', children: <CustomerQuotationsTab customerId={c.id} /> })
  }

  return (
    <>
      <PageHeader
        title={<>{c.companyName} <StatusTag status={c.status} /></>}
        subtitle={`${c.customerCode} · ${[c.city, c.state].filter(Boolean).join(', ')}`}
        actions={
          <>
            <Can perm="UPDATE_CUSTOMERS"><Button icon={<EditOutlined />} onClick={() => navigate(`/customers/${c.id}/edit`)}>Edit</Button></Can>
            <Can perm="DEACTIVATE_CUSTOMERS">
              <Popconfirm
                title={c.status === 'ACTIVE' ? 'Deactivate this customer?' : 'Activate this customer?'}
                description={c.status === 'ACTIVE' ? 'Existing quotations keep the customer details.' : undefined}
                onConfirm={() => run(() => api.post<Customer>(`/customers/${c.id}/${c.status === 'ACTIVE' ? 'deactivate' : 'activate'}`), 'Status updated')}
              >
                <Button danger={c.status === 'ACTIVE'}>{c.status === 'ACTIVE' ? 'Deactivate' : 'Activate'}</Button>
              </Popconfirm>
            <Can perm="CREATE_QUOTATIONS">
              <Button type="primary" disabled={c.status !== 'ACTIVE'} onClick={() => navigate(`/quotations/new?customerId=${c.id}`)}>New quotation</Button>
            </Can>
            </Can>
          </>
        }
      />
      <Tabs items={tabs} />

      {contactModal && (
        <ContactModal
          contact={contactModal === 'new' ? undefined : contactModal}
          onCancel={() => setContactModal(null)}
          onSubmit={async (values) => {
            const ok = await run(
              () => contactModal === 'new'
                ? api.post<Customer>(`/customers/${c.id}/contacts`, values)
                : api.put<Customer>(`/customers/${c.id}/contacts/${contactModal.id}`, values),
              'Contact saved',
            )
            if (ok) setContactModal(null)
          }}
        />
      )}
      {addressModal && (
        <Modal open title={addressModal === 'new' ? 'Add address' : 'Edit address'} footer={null} onCancel={() => setAddressModal(null)} destroyOnHidden>
          <AddressForm
            initial={addressModal === 'new' ? undefined : { ...addressModal, label: addressModal.label ?? '', line2: addressModal.line2 ?? '', city: addressModal.city ?? '', pincode: addressModal.pincode ?? '' }}
            onCancel={() => setAddressModal(null)}
            onSubmit={async (values) => {
              const ok = await run(
                () => addressModal === 'new'
                  ? api.post<Customer>(`/customers/${c.id}/addresses`, values)
                  : api.put<Customer>(`/customers/${c.id}/addresses/${addressModal.id}`, values),
                'Address saved',
              )
              if (ok) setAddressModal(null)
            }}
          />
        </Modal>
      )}
    </>
  )
}

function ContactModal({ contact, onCancel, onSubmit }: { contact?: CustomerContact; onCancel: () => void; onSubmit: (v: Record<string, unknown>) => Promise<void> }) {
  const [values, setValues] = useState({ name: contact?.name ?? '', designation: contact?.designation ?? '', mobile: contact?.mobile ?? '', email: contact?.email ?? '', primary: contact?.primary ?? false })
  const [saving, setSaving] = useState(false)
  const set = (k: string, v: unknown) => setValues((s) => ({ ...s, [k]: v }))
  return (
    <Modal
      open
      title={contact ? 'Edit contact' : 'Add contact'}
      onCancel={onCancel}
      okText="Save"
      confirmLoading={saving}
      okButtonProps={{ disabled: !values.name.trim() }}
      onOk={async () => {
        setSaving(true)
        await onSubmit({ ...values, designation: values.designation || undefined, mobile: values.mobile || undefined, email: values.email || undefined })
        setSaving(false)
      }}
    >
      <Form layout="vertical">
        <Form.Item label="Name" required><Input value={values.name} onChange={(e) => set('name', e.target.value)} /></Form.Item>
        <Form.Item label="Designation"><Input value={values.designation} onChange={(e) => set('designation', e.target.value)} /></Form.Item>
        <Form.Item label="Mobile"><Input value={values.mobile} onChange={(e) => set('mobile', e.target.value)} /></Form.Item>
        <Form.Item label="Email"><Input value={values.email} onChange={(e) => set('email', e.target.value)} /></Form.Item>
        <Checkbox checked={values.primary} onChange={(e) => set('primary', e.target.checked)}>Primary contact</Checkbox>
      </Form>
    </Modal>
  )
}
