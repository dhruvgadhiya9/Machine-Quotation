import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { Button, Card, Input, Select, Space, Table } from 'antd'
import { PlusOutlined } from '@ant-design/icons'
import { api, type Page } from '../../api/client'
import { CUSTOMER_TYPES, type Customer, type CustomerSummary, type RecordStatus } from '../../api/types'
import { Can } from '../../auth/AuthContext'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { INDIAN_STATES, formatDate } from '../../utils/format'
import { CustomerForm } from './CustomerForm'

export function CustomersPage() {
  const navigate = useNavigate()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<RecordStatus | undefined>('ACTIVE')
  const [type, setType] = useState<string | undefined>()
  const [stateCode, setStateCode] = useState<string | undefined>()
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState<string | undefined>()

  const list = useQuery({
    queryKey: ['customers', q, status, type, stateCode, page, sort],
    queryFn: () => api.get<Page<CustomerSummary>>('/customers', { params: { q: q || undefined, status, type, stateCode, page, size: 20, sort } }),
    placeholderData: keepPreviousData,
  })

  return (
    <>
      <PageHeader
        title="Customers"
        subtitle="Search by company name, mobile, GSTIN or customer code"
        actions={<Can perm="CREATE_CUSTOMERS"><Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/customers/new')}>Add customer</Button></Can>}
      />
      <Card>
        <Space wrap style={{ marginBottom: 16 }}>
          <Input.Search placeholder="Name, mobile, GSTIN, code" allowClear onSearch={(v) => { setQ(v); setPage(0) }} style={{ width: 280 }} />
          <Select placeholder="Status" allowClear value={status} onChange={(v) => { setStatus(v); setPage(0) }} style={{ width: 130 }} options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'INACTIVE', label: 'Inactive' }]} />
          <Select placeholder="Type" allowClear value={type} onChange={(v) => { setType(v); setPage(0) }} style={{ width: 160 }} options={CUSTOMER_TYPES.map((t) => ({ value: t, label: t.charAt(0) + t.slice(1).toLowerCase() }))} />
          <Select placeholder="State" allowClear showSearch={{ optionFilterProp: 'label' }} value={stateCode} onChange={(v) => { setStateCode(v); setPage(0) }} style={{ width: 200 }} options={INDIAN_STATES.map((s) => ({ value: s.code, label: s.name }))} />
        </Space>
        {list.isError ? (
          <ErrorState error={list.error} onRetry={() => list.refetch()} />
        ) : (
          <Table<CustomerSummary>
            rowKey="id"
            loading={list.isFetching}
            dataSource={list.data?.content}
            scroll={{ x: 900 }}
            onChange={(_, __, sorter) => {
              const s = Array.isArray(sorter) ? sorter[0] : sorter
              setSort(s?.order ? `${String(s.field)},${s.order === 'ascend' ? 'asc' : 'desc'}` : undefined)
            }}
            pagination={{ current: page + 1, pageSize: 20, total: list.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false, showTotal: (t) => `${t} customers` }}
            onRow={(r) => ({ onClick: () => navigate(`/customers/${r.id}`), style: { cursor: 'pointer' } })}
            columns={[
              { title: 'Code', dataIndex: 'customerCode', sorter: true, width: 120 },
              { title: 'Company', dataIndex: 'companyName', sorter: true, render: (v, r) => <><Link to={`/customers/${r.id}`} onClick={(e) => e.stopPropagation()}>{v}</Link><div className="muted">{r.contactPerson}</div></> },
              { title: 'Mobile', dataIndex: 'mobile' },
              { title: 'GSTIN', dataIndex: 'gstin' },
              { title: 'City', dataIndex: 'city', sorter: true, render: (v, r) => [v, r.state].filter(Boolean).join(', ') },
              { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
              { title: 'Added', dataIndex: 'createdAt', sorter: true, render: formatDate },
            ]}
          />
        )}
      </Card>
    </>
  )
}

export function CustomerEditPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const isNew = !id
  const customer = useQuery({ queryKey: ['customer', id], queryFn: () => api.get<Customer>(`/customers/${id}`), enabled: !isNew })

  if (!isNew && customer.isLoading) return <Loading />
  if (!isNew && customer.isError) return <ErrorState error={customer.error} />
  return (
    <>
      <PageHeader title={isNew ? 'Add customer' : `Edit ${customer.data?.companyName}`} />
      <Card>
        <CustomerForm
          customer={customer.data}
          onSaved={(c) => {
            queryClient.setQueryData(['customer', String(c.id)], c)
            queryClient.invalidateQueries({ queryKey: ['customers'] })
            navigate(`/customers/${c.id}`)
          }}
          onCancel={() => navigate(isNew ? '/customers' : `/customers/${id}`)}
        />
      </Card>
    </>
  )
}
