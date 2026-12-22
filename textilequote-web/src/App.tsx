import { Routes, Route } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import axios from 'axios'
import { Card, Result, Spin } from 'antd'

function SystemStatus() {
  const health = useQuery({
    queryKey: ['health'],
    queryFn: async () => (await axios.get<{ status: string }>('/actuator/health')).data,
  })
  if (health.isLoading) return <Spin />
  return (
    <Result
      status={health.data?.status === 'UP' ? 'success' : 'warning'}
      title="TextileQuote"
      subTitle={health.data?.status === 'UP' ? 'API is reachable' : 'API is not reachable'}
    />
  )
}

export default function App() {
  return (
    <Routes>
      <Route path="*" element={<Card style={{ maxWidth: 480, margin: '80px auto' }}><SystemStatus /></Card>} />
    </Routes>
  )
}
