import type { ReactNode } from 'react'
import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { Result } from 'antd'
import { useAuth } from './auth/AuthContext'
import { AppLayout } from './layout/AppLayout'
import { Loading } from './components/common'
import { LoginPage } from './pages/auth/LoginPage'
import { RegisterPage } from './pages/auth/RegisterPage'
import { ForgotPasswordPage, ResetPasswordPage } from './pages/auth/PasswordPages'
import { DashboardPage } from './pages/dashboard/DashboardPage'
import { EmployeesPage } from './pages/employees/EmployeesPage'
import { SettingsPage } from './pages/settings/SettingsPage'
import { ProfilePage } from './pages/profile/ProfilePage'
import { CustomerEditPage, CustomersPage } from './pages/customers/CustomersPage'
import { CustomerDetailsPage } from './pages/customers/CustomerDetailsPage'

function RequireAuth({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth()
  const location = useLocation()
  if (loading) return <Loading />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  return <>{children}</>
}

function RequirePerm({ perm, children }: { perm: string[]; children: ReactNode }) {
  const { can } = useAuth()
  if (!can(...perm)) return <Result status="403" title="Access denied" subTitle="You do not have permission to open this page." />
  return <>{children}</>
}

function PublicOnly({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth()
  if (loading) return <Loading />
  return user ? <Navigate to="/" replace /> : <>{children}</>
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<PublicOnly><LoginPage /></PublicOnly>} />
      <Route path="/register" element={<PublicOnly><RegisterPage /></PublicOnly>} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      <Route path="/reset-password" element={<ResetPasswordPage />} />
      <Route element={<RequireAuth><AppLayout /></RequireAuth>}>
        <Route index element={<DashboardPage />} />
        <Route path="employees" element={<RequirePerm perm={['VIEW_USERS']}><EmployeesPage /></RequirePerm>} />
        <Route path="settings" element={<RequirePerm perm={['VIEW_COMPANY']}><SettingsPage /></RequirePerm>} />
        <Route path="customers" element={<RequirePerm perm={['VIEW_CUSTOMERS']}><CustomersPage /></RequirePerm>} />
        <Route path="customers/new" element={<RequirePerm perm={['CREATE_CUSTOMERS']}><CustomerEditPage /></RequirePerm>} />
        <Route path="customers/:id" element={<RequirePerm perm={['VIEW_CUSTOMERS']}><CustomerDetailsPage /></RequirePerm>} />
        <Route path="customers/:id/edit" element={<RequirePerm perm={['UPDATE_CUSTOMERS']}><CustomerEditPage /></RequirePerm>} />
        <Route path="profile" element={<ProfilePage />} />
        <Route path="*" element={<Result status="404" title="Page not found" />} />
      </Route>
    </Routes>
  )
}
