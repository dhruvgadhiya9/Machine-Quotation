import { useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { Avatar, Button, Card, Input, Select, Space, Table } from 'antd'
import { PictureOutlined, PlusOutlined } from '@ant-design/icons'
import { api, type Page } from '../../api/client'
import type { Machine, MachineCategory, MachineSummary, RecordStatus } from '../../api/types'
import { Can } from '../../auth/AuthContext'
import { ErrorState, Loading, PageHeader, StatusTag } from '../../components/common'
import { formatDate, formatMoney } from '../../utils/format'
import { MachineForm } from './MachineForm'

export function MachinesPage() {
  const navigate = useNavigate()
  const [q, setQ] = useState('')
  const [status, setStatus] = useState<RecordStatus | undefined>('ACTIVE')
  const [categoryId, setCategoryId] = useState<number | undefined>()
  const [brand, setBrand] = useState<string | undefined>()
  const [page, setPage] = useState(0)
  const [sort, setSort] = useState<string | undefined>()
  const categories = useQuery({ queryKey: ['categories', 'all'], queryFn: () => api.get<MachineCategory[]>('/machine-categories') })
  const brands = useQuery({ queryKey: ['machine-brands'], queryFn: () => api.get<string[]>('/machines/brands') })
  const list = useQuery({
    queryKey: ['machines', q, status, categoryId, brand, page, sort],
    queryFn: () => api.get<Page<MachineSummary>>('/machines', { params: { q: q || undefined, status, categoryId, brand, page, size: 20, sort } }),
    placeholderData: keepPreviousData,
  })

  return (
    <>
      <PageHeader
        title="Machine catalogue"
        subtitle="Machines with specifications, images, brochures and accessories"
        actions={<Can perm="CREATE_MACHINES"><Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/machines/new')}>Add machine</Button></Can>}
      />
      <Card>
        <Space wrap style={{ marginBottom: 16 }}>
          <Input.Search placeholder="Name, code, model, brand" allowClear onSearch={(v) => { setQ(v); setPage(0) }} style={{ width: 260 }} />
          <Select placeholder="Category" allowClear value={categoryId} onChange={(v) => { setCategoryId(v); setPage(0) }} style={{ width: 200 }}
            options={(categories.data ?? []).map((c) => ({ value: c.id, label: c.name }))} />
          <Select placeholder="Brand" allowClear showSearch value={brand} onChange={(v) => { setBrand(v); setPage(0) }} style={{ width: 160 }}
            options={(brands.data ?? []).map((b) => ({ value: b, label: b }))} />
          <Select placeholder="Status" allowClear value={status} onChange={(v) => { setStatus(v); setPage(0) }} style={{ width: 130 }}
            options={[{ value: 'ACTIVE', label: 'Active' }, { value: 'INACTIVE', label: 'Inactive' }]} />
        </Space>
        {list.isError ? (
          <ErrorState error={list.error} onRetry={() => list.refetch()} />
        ) : (
          <Table<MachineSummary>
            rowKey="id"
            loading={list.isFetching}
            dataSource={list.data?.content}
            scroll={{ x: 900 }}
            onChange={(_, __, sorter) => {
              const s = Array.isArray(sorter) ? sorter[0] : sorter
              setSort(s?.order ? `${String(s.field)},${s.order === 'ascend' ? 'asc' : 'desc'}` : undefined)
            }}
            pagination={{ current: page + 1, pageSize: 20, total: list.data?.totalElements, onChange: (p) => setPage(p - 1), showSizeChanger: false, showTotal: (t) => `${t} machines` }}
            onRow={(r) => ({ onClick: () => navigate(`/machines/${r.id}`), style: { cursor: 'pointer' } })}
            columns={[
              { title: '', dataIndex: 'primaryImageUrl', width: 64, render: (url) => <Avatar shape="square" size={44} src={url} icon={!url && <PictureOutlined />} /> },
              { title: 'Machine', dataIndex: 'name', sorter: true, render: (v, r) => <>{v}<div className="muted">{r.machineCode}{r.modelNumber && ` · ${r.modelNumber}`}</div></> },
              { title: 'Category', render: (_, r) => r.category.name },
              { title: 'Brand', dataIndex: 'brand', sorter: true },
              { title: 'Price', dataIndex: 'standardPrice', sorter: true, align: 'right', render: (v, r) => <>{formatMoney(v, r.currency)}<div className="muted">{r.pricingType === 'TAX_INCLUSIVE' ? 'incl.' : '+'} GST {Number(r.gstRate)}%</div></> },
              { title: 'Status', dataIndex: 'status', render: (s) => <StatusTag status={s} /> },
              { title: 'Updated', dataIndex: 'updatedAt', sorter: true, render: formatDate },
            ]}
          />
        )}
      </Card>
    </>
  )
}

export function MachineEditPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const machine = useQuery({ queryKey: ['machine', id], queryFn: () => api.get<Machine>(`/machines/${id}`), enabled: !!id })
  if (id && machine.isLoading) return <Loading />
  if (id && machine.isError) return <ErrorState error={machine.error} />
  return (
    <>
      <PageHeader title={id ? `Edit ${machine.data?.name}` : 'Add machine'} />
      <MachineForm
        machine={machine.data}
        onSaved={(m) => {
          queryClient.setQueryData(['machine', String(m.id)], m)
          queryClient.invalidateQueries({ queryKey: ['machines'] })
          queryClient.invalidateQueries({ queryKey: ['machine-brands'] })
          navigate(`/machines/${m.id}`)
        }}
        onCancel={() => navigate(id ? `/machines/${id}` : '/machines')}
      />
    </>
  )
}
