import { useMemo, useState } from 'react'
import { Link, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { Avatar, Button, Drawer, Dropdown, Grid, Layout, Menu, Typography } from 'antd'
import {
  AppstoreOutlined,
  AuditOutlined,
  BarChartOutlined,
  CheckSquareOutlined,
  ClusterOutlined,
  DashboardOutlined,
  FileTextOutlined,
  LogoutOutlined,
  MenuOutlined,
  SettingOutlined,
  TeamOutlined,
  ToolOutlined,
  UserOutlined,
  IdcardOutlined,
} from '@ant-design/icons'
import { useAuth } from '../auth/AuthContext'

const { Header, Sider, Content } = Layout

interface NavItem {
  key: string
  label: string
  icon: React.ReactNode
  perms: string[]
}

export const NAV_ITEMS: NavItem[] = [
  { key: '/', label: 'Dashboard', icon: <DashboardOutlined />, perms: [] },
  { key: '/customers', label: 'Customers', icon: <TeamOutlined />, perms: ['VIEW_CUSTOMERS'] },
  { key: '/machines', label: 'Machine Catalogue', icon: <ToolOutlined />, perms: ['VIEW_MACHINES'] },
  { key: '/categories', label: 'Machine Categories', icon: <ClusterOutlined />, perms: ['VIEW_MACHINES'] },
  { key: '/accessories', label: 'Accessories', icon: <AppstoreOutlined />, perms: ['VIEW_MACHINES'] },
  { key: '/quotations', label: 'Quotations', icon: <FileTextOutlined />, perms: ['VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS'] },
  { key: '/approvals', label: 'Approvals', icon: <CheckSquareOutlined />, perms: ['APPROVE_QUOTATIONS'] },
  { key: '/employees', label: 'Employees', icon: <IdcardOutlined />, perms: ['VIEW_USERS'] },
  { key: '/reports', label: 'Reports', icon: <BarChartOutlined />, perms: ['VIEW_REPORTS'] },
  { key: '/audit', label: 'Audit History', icon: <AuditOutlined />, perms: ['VIEW_AUDIT_LOGS'] },
  { key: '/settings', label: 'Settings', icon: <SettingOutlined />, perms: ['VIEW_COMPANY'] },
]

export function AppLayout() {
  const { user, can, signOut } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const screens = Grid.useBreakpoint()
  const [mobileOpen, setMobileOpen] = useState(false)
  const isMobile = !screens.lg

  const items = useMemo(
    () =>
      NAV_ITEMS.filter((i) => i.perms.length === 0 || can(...i.perms)).map((i) => ({
        key: i.key,
        icon: i.icon,
        label: <Link to={i.key} onClick={() => setMobileOpen(false)}>{i.label}</Link>,
      })),
    [can],
  )

  const selected =
    NAV_ITEMS.map((i) => i.key)
      .filter((k) => (k === '/' ? location.pathname === '/' : location.pathname.startsWith(k)))
      .sort((a, b) => b.length - a.length)[0] ?? '/'

  const brand = (
    <div style={{ height: 64, display: 'flex', alignItems: 'center', gap: 10, padding: '0 20px', color: '#fff' }}>
      <div style={{ width: 32, height: 32, borderRadius: 6, background: '#3b6fb6', display: 'grid', placeItems: 'center', fontWeight: 700 }}>
        TQ
      </div>
      <div style={{ lineHeight: 1.2 }}>
        <div style={{ fontWeight: 600, fontSize: 16 }}>TextileQuote</div>
        <div style={{ fontSize: 11, opacity: 0.7, maxWidth: 150, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
          {user?.company.name}
        </div>
      </div>
    </div>
  )

  const menu = <Menu theme="dark" mode="inline" selectedKeys={[selected]} items={items} style={{ borderInlineEnd: 0 }} />

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {!isMobile && (
        <Sider width={240} style={{ position: 'sticky', top: 0, height: '100vh', overflow: 'auto' }}>
          {brand}
          {menu}
        </Sider>
      )}
      {isMobile && (
        <Drawer
          open={mobileOpen}
          onClose={() => setMobileOpen(false)}
          placement="left"
          size={260}
          styles={{ body: { padding: 0, background: '#132b4f' }, header: { display: 'none' } }}
        >
          {brand}
          {menu}
        </Drawer>
      )}
      <Layout>
        <Header style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', borderBottom: '1px solid #e2e8f0', position: 'sticky', top: 0, zIndex: 10 }}>
          <div>
            {isMobile && <Button type="text" icon={<MenuOutlined />} onClick={() => setMobileOpen(true)} aria-label="Open menu" />}
          </div>
          <Dropdown
            menu={{
              items: [
                { key: 'profile', icon: <UserOutlined />, label: 'My profile & sessions', onClick: () => navigate('/profile') },
                { type: 'divider' },
                { key: 'logout', icon: <LogoutOutlined />, label: 'Sign out', onClick: () => signOut().then(() => navigate('/login')) },
              ],
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer' }}>
              <Avatar style={{ background: '#1d3f72' }}>{user?.fullName.charAt(0).toUpperCase()}</Avatar>
              {!isMobile && (
                <div style={{ lineHeight: 1.2 }}>
                  <Typography.Text strong>{user?.fullName}</Typography.Text>
                  <div className="muted" style={{ fontSize: 12 }}>{user?.roleName}</div>
                </div>
              )}
            </div>
          </Dropdown>
        </Header>
        <Content style={{ padding: isMobile ? 12 : 24, maxWidth: 1440, width: '100%', margin: '0 auto' }}>
          <Outlet />
        </Content>
      </Layout>
    </Layout>
  )
}
