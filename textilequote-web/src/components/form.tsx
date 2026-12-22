import type { ReactNode } from 'react'
import { Form } from 'antd'
import {
  Controller,
  type Control,
  type FieldPath,
  type FieldValues,
  type UseFormSetError,
} from 'react-hook-form'
import { ApiError } from '../api/client'

interface FieldProps<T extends FieldValues> {
  control: Control<T>
  name: FieldPath<T>
  label?: ReactNode
  required?: boolean
  extra?: ReactNode
  valuePropName?: string
  children: (field: {
    value: never
    onChange: (...event: unknown[]) => void
    onBlur: () => void
    name: string
    id: string
    status?: 'error'
  }) => ReactNode
}

/** Binds a react-hook-form field to an Ant Design Form.Item with validation message. */
export function Field<T extends FieldValues>({ control, name, label, required, extra, children }: FieldProps<T>) {
  return (
    <Controller
      control={control}
      name={name}
      render={({ field, fieldState }) => (
        <Form.Item
          label={label}
          required={required}
          extra={extra}
          htmlFor={name}
          validateStatus={fieldState.error ? 'error' : undefined}
          help={fieldState.error?.message}
        >
          {children({
            value: field.value as never,
            onChange: field.onChange,
            onBlur: field.onBlur,
            name: field.name,
            id: name,
            status: fieldState.error ? 'error' : undefined,
          })}
        </Form.Item>
      )}
    />
  )
}

/** Copies server-side validation errors onto the form; returns a message for anything not field-specific. */
export function applyServerErrors<T extends FieldValues>(error: unknown, setError: UseFormSetError<T>): string {
  if (error instanceof ApiError) {
    for (const fe of error.fieldErrors) {
      setError(fe.field as FieldPath<T>, { type: 'server', message: fe.message })
    }
    return error.message
  }
  return error instanceof Error ? error.message : 'Something went wrong'
}

/** Turns empty strings into undefined so optional server-side patterns are not applied to blanks. */
export function clean<T extends Record<string, unknown>>(values: T): T {
  const out: Record<string, unknown> = {}
  for (const [k, v] of Object.entries(values)) {
    out[k] = typeof v === 'string' && v.trim() === '' ? undefined : typeof v === 'string' ? v.trim() : v
  }
  return out as T
}
