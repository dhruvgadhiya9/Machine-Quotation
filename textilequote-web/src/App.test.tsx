import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { App as AntApp } from 'antd'
import App from './App'
import { AuthProvider } from './auth/AuthContext'

function renderAt(path: string) {
  sessionStorage.clear()
  localStorage.clear()
  return render(
    <AntApp>
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={[path]}>
          <AuthProvider>
            <App />
          </AuthProvider>
        </MemoryRouter>
      </QueryClientProvider>
    </AntApp>,
  )
}

it('redirects unauthenticated users to the sign-in page', async () => {
  renderAt('/employees')
  expect(await screen.findByRole('button', { name: /sign in/i })).toBeInTheDocument()
})

it('shows the company registration form', async () => {
  renderAt('/register')
  expect(await screen.findByText('Register your company')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: /create company account/i })).toBeInTheDocument()
})
