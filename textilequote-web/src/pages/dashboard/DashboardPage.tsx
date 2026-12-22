import { Link } from 'react-router-dom'
import { Card, Col, Row, Typography } from 'antd'
import { IdcardOutlined, SettingOutlined } from '@ant-design/icons'
import { useAuth } from '../../auth/AuthContext'
import { PageHeader } from '../../components/common'

export function DashboardPage() {
  const { user, can } = useAuth()
  const links = [
    { to: '/settings', title: 'Company profile & settings', text: 'Branding, bank details and quotation numbering', icon: <SettingOutlined />, perm: 'VIEW_COMPANY' },
    { to: '/employees', title: 'Employees', text: 'Invite your sales team and assign roles', icon: <IdcardOutlined />, perm: 'VIEW_USERS' },
  ].filter((l) => can(l.perm))

  return (
    <>
      <PageHeader title={`Welcome, ${user?.fullName}`} subtitle={user?.company.name} />
      <Row gutter={[16, 16]}>
        {links.map((l) => (
          <Col xs={24} md={12} xl={8} key={l.to}>
            <Link to={l.to}>
              <Card hoverable>
                <div style={{ fontSize: 24, color: '#1d3f72' }}>{l.icon}</div>
                <Typography.Title level={5}>{l.title}</Typography.Title>
                <Typography.Text type="secondary">{l.text}</Typography.Text>
              </Card>
            </Link>
          </Col>
        ))}
      </Row>
    </>
  )
}
