import axios, { AxiosError, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios'

export interface ApiEnvelope<T> {
  success: boolean
  data: T
  message?: string
  errors?: { field: string; message: string }[]
  timestamp: string
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export class ApiError extends Error {
  status: number
  fieldErrors: { field: string; message: string }[]

  constructor(status: number, message: string, fieldErrors: { field: string; message: string }[] = []) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

const ACCESS_KEY = 'tq.accessToken'
const REFRESH_KEY = 'tq.refreshToken'

export const tokenStore = {
  get access() {
    return sessionStorage.getItem(ACCESS_KEY)
  },
  get refresh() {
    return localStorage.getItem(REFRESH_KEY)
  },
  set(access: string, refresh: string) {
    sessionStorage.setItem(ACCESS_KEY, access)
    localStorage.setItem(REFRESH_KEY, refresh)
  },
  clear() {
    sessionStorage.removeItem(ACCESS_KEY)
    localStorage.removeItem(REFRESH_KEY)
  },
}

export const http = axios.create({
  baseURL: `${import.meta.env.VITE_API_BASE_URL ?? ''}/api/v1`,
  timeout: 60000,
})

http.interceptors.request.use((config) => {
  const token = tokenStore.access
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

let refreshing: Promise<string | null> | null = null
let onSessionExpired: () => void = () => {}

export function setSessionExpiredHandler(handler: () => void) {
  onSessionExpired = handler
}

async function refreshAccessToken(): Promise<string | null> {
  const refreshToken = tokenStore.refresh
  if (!refreshToken) return null
  try {
    const res = await axios.post<ApiEnvelope<{ accessToken: string; refreshToken: string }>>(
      `${http.defaults.baseURL}/auth/refresh`,
      { refreshToken },
    )
    tokenStore.set(res.data.data.accessToken, res.data.data.refreshToken)
    return res.data.data.accessToken
  } catch {
    tokenStore.clear()
    return null
  }
}

http.interceptors.response.use(
  (res) => res,
  async (error: AxiosError<ApiEnvelope<unknown>>) => {
    const original = error.config as (InternalAxiosRequestConfig & { _retried?: boolean }) | undefined
    const isAuthCall = original?.url?.startsWith('/auth/') && !original.url.startsWith('/auth/me')
    if (error.response?.status === 401 && original && !original._retried && !isAuthCall) {
      original._retried = true
      refreshing ??= refreshAccessToken().finally(() => {
        refreshing = null
      })
      const token = await refreshing
      if (token) {
        original.headers.Authorization = `Bearer ${token}`
        return http(original)
      }
      onSessionExpired()
    }
    return Promise.reject(toApiError(error))
  },
)

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as ApiEnvelope<unknown> | undefined
    if (!error.response) return new ApiError(0, 'Cannot reach the server. Check your network connection.')
    return new ApiError(error.response.status, body?.message ?? error.message, body?.errors ?? [])
  }
  return new ApiError(0, error instanceof Error ? error.message : 'Unknown error')
}

/** Typed helpers that unwrap the response envelope. */
export const api = {
  async get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return (await http.get<ApiEnvelope<T>>(url, config)).data.data
  },
  async post<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return (await http.post<ApiEnvelope<T>>(url, body, config)).data.data
  },
  async put<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return (await http.put<ApiEnvelope<T>>(url, body, config)).data.data
  },
  async patch<T>(url: string, body?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return (await http.patch<ApiEnvelope<T>>(url, body, config)).data.data
  },
  async delete<T = void>(url: string, config?: AxiosRequestConfig): Promise<T> {
    return (await http.delete<ApiEnvelope<T>>(url, config)).data?.data
  },
  async blob(url: string, config?: AxiosRequestConfig): Promise<Blob> {
    return (await http.get<Blob>(url, { ...config, responseType: 'blob' })).data
  },
  async upload<T>(url: string, form: FormData): Promise<T> {
    return (await http.post<ApiEnvelope<T>>(url, form)).data.data
  },
}
