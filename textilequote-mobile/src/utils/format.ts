/** Display formatting only: every amount shown comes from the backend; the app never computes money. */
const SYMBOLS: Record<string, string> = { INR: '₹', USD: '$', EUR: '€', GBP: '£' };

function group(whole: string, indian: boolean): string {
  if (!indian) return whole.replace(/\B(?=(\d{3})+(?!\d))/g, ',');
  if (whole.length <= 3) return whole;
  const last3 = whole.slice(-3);
  const rest = whole.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ',');
  return `${rest},${last3}`;
}

/** Formats a decimal string such as "2950000.00" without converting it to a float. */
export function formatMoney(value: string | null | undefined, currency = 'INR'): string {
  if (value === null || value === undefined || value === '') return '—';
  const m = /^(-?)(\d+)(?:\.(\d+))?$/.exec(value.trim());
  if (!m) return value;
  const fraction = ((m[3] ?? '') + '00').slice(0, 2);
  const symbol = SYMBOLS[currency] ?? `${currency} `;
  return `${m[1]}${symbol}${group(m[2].replace(/^0+(?=\d)/, ''), currency === 'INR')}.${fraction}`;
}

export function formatQty(value: string | undefined): string {
  if (!value) return '';
  return value.includes('.') ? value.replace(/\.?0+$/, '') : value;
}

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export function formatDate(value?: string | null): string {
  if (!value) return '—';
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!m) return value;
  return `${m[3]} ${MONTHS[Number(m[2]) - 1]} ${m[1]}`;
}

export function statusLabel(s: string): string {
  const t = s.replace(/_/g, ' ').toLowerCase();
  return t.charAt(0).toUpperCase() + t.slice(1);
}

/** Validates a decimal entered by the user before it is sent to the backend. */
export function isDecimal(value: string, maxFraction = 2): boolean {
  return new RegExp(`^\\d{1,13}(\\.\\d{1,${maxFraction}})?$`).test(value.trim());
}
