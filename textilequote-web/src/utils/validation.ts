import { z } from 'zod'

/** Client-side checks mirror the server's rules for fast feedback; the server re-validates everything. */
const optional = (schema: z.ZodString) => z.union([z.literal(''), schema]).optional()

export const gstinSchema = optional(
  z.string().trim().toUpperCase().regex(/^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$/, 'Invalid GSTIN'),
)
export const panSchema = optional(z.string().trim().toUpperCase().regex(/^[A-Z]{5}[0-9]{4}[A-Z]$/, 'Invalid PAN'))
export const ifscSchema = optional(z.string().trim().toUpperCase().regex(/^[A-Z]{4}0[A-Z0-9]{6}$/, 'Invalid IFSC'))
export const mobileSchema = optional(z.string().trim().regex(/^[+0-9 ()-]{7,20}$/, 'Invalid mobile number'))
export const optionalEmail = z.union([z.literal(''), z.email('Invalid email')]).optional()
export const passwordSchema = z
  .string()
  .regex(/^(?=.*[A-Za-z])(?=.*\d).{8,72}$/, 'At least 8 characters with letters and numbers')

/** Money is kept as a decimal string end-to-end (never a JS float) and parsed by the server as BigDecimal. */
export const moneySchema = z
  .string()
  .trim()
  .regex(/^\d{1,13}(\.\d{1,2})?$/, 'Enter an amount with up to 2 decimals')
