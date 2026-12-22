import type { ThemeConfig } from 'antd'

/** TextileQuote design tokens: deep industrial blue, slate, light neutral background. */
export const colors = {
  primary: '#1d3f72',
  primaryDark: '#132b4f',
  slate: '#475569',
  background: '#f4f6f9',
  card: '#ffffff',
  success: '#16a34a',
  warning: '#d97706',
  error: '#dc2626',
  border: '#e2e8f0',
}

export const theme: ThemeConfig = {
  token: {
    colorPrimary: colors.primary,
    colorSuccess: colors.success,
    colorWarning: colors.warning,
    colorError: colors.error,
    colorBgLayout: colors.background,
    colorTextSecondary: colors.slate,
    borderRadius: 6,
    fontFamily: "Inter, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif",
    fontSize: 14,
  },
  components: {
    Layout: { siderBg: colors.primaryDark, headerBg: '#ffffff', headerPadding: '0 24px' },
    Menu: { darkItemBg: colors.primaryDark, darkSubMenuItemBg: colors.primaryDark, darkItemSelectedBg: colors.primary },
    Card: { headerFontSize: 15 },
    Table: { headerBg: '#f8fafc' },
  },
}
