import { formatDate, formatMoney, formatQty, isDecimal } from '../src/utils/format';

test('formats server decimals with Indian grouping without floating point', () => {
  expect(formatMoney('2950000.00', 'INR')).toBe('₹29,50,000.00');
  expect(formatMoney('123456789.5', 'INR')).toBe('₹12,34,56,789.50');
  expect(formatMoney('999', 'INR')).toBe('₹999.00');
  expect(formatMoney('-1500.00', 'INR')).toBe('-₹1,500.00');
  expect(formatMoney('1234567.80', 'USD')).toBe('$1,234,567.80');
  expect(formatMoney('1000.00', 'AED')).toBe('AED 1,000.00');
  expect(formatMoney(undefined)).toBe('—');
});

test('quantities, dates and input validation', () => {
  expect(formatQty('2.500')).toBe('2.5');
  expect(formatQty('3.000')).toBe('3');
  expect(formatDate('2026-12-22')).toBe('22 Dec 2026');
  expect(isDecimal('150000.50')).toBe(true);
  expect(isDecimal('1e5')).toBe(false);
  expect(isDecimal('2.125', 3)).toBe(true);
  expect(isDecimal('-2')).toBe(false);
});
