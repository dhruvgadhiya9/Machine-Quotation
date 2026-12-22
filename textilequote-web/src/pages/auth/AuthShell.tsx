import type { ReactNode } from 'react'
import { Card, Typography } from 'antd'

export function AuthShell({ title, subtitle, children, wide }: { title: string; subtitle?: string; children: ReactNode; wide?: boolean }) {
  return (
    <div
      style={{
        minHeight: '100vh',
        display: 'grid',
        placeItems: 'center',
        padding: 16,
        background: 'linear-gradient(135deg, #132b4f 0%, #1d3f72 55%, #475569 100%)',
      }}
    >
      <div style={{ width: '100%', maxWidth: wide ? 640 : 420 }}>
        <div style={{ textAlign: 'center', color: '#fff', marginBottom: 20 }}>
          <div style={{ fontSize: 28, fontWeight: 700, letterSpacing: 0.5 }}>TextileQuote</div>
          <div style={{ opacity: 0.8 }}>Quotation management for textile machinery dealers</div>
        </div>
        <Card>
          <Typography.Title level={4} style={{ marginTop: 0 }}>{title}</Typography.Title>
          {subtitle && <Typography.Paragraph type="secondary">{subtitle}</Typography.Paragraph>}
          {children}
        </Card>
      </div>
    </div>
  )
}
