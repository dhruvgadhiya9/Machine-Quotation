import { useState } from 'react'
import { Segmented, Table } from 'antd'
import dayjs from 'dayjs'
import type { TrendPoint } from '../../api/reportTypes'
import { formatMoney } from '../../utils/format'

const BAR = '#257de0' // validated categorical slot 1 (single series)
const H = 180
const PAD_LEFT = 8
const PAD_BOTTOM = 22

/** Monthly quoted value in the primary currency: one series, so no legend; hover shows the month's detail. */
export function TrendChart({ points, currency }: { points: TrendPoint[]; currency: string }) {
  const [view, setView] = useState<'chart' | 'table'>('chart')
  const [hover, setHover] = useState<number | null>(null)
  const values = points.map((p) => Number(p.quotedValue))
  const max = Math.max(...values, 0)
  const width = 640
  const slot = (width - PAD_LEFT) / Math.max(points.length, 1)
  const barW = Math.min(28, slot - 8)
  const label = (m: string) => dayjs(`${m}-01`).format('MMM YY')

  return (
    <div>
      <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 8 }}>
        <Segmented size="small" value={view} onChange={(v) => setView(v as 'chart' | 'table')} options={[{ value: 'chart', label: 'Chart' }, { value: 'table', label: 'Table' }]} />
      </div>
      {view === 'table' ? (
        <Table size="small" rowKey="month" pagination={false} dataSource={points}
          columns={[
            { title: 'Month', dataIndex: 'month', render: label },
            { title: 'Created', dataIndex: 'created', align: 'right' },
            { title: 'Accepted', dataIndex: 'accepted', align: 'right' },
            { title: `Quoted (${currency})`, dataIndex: 'quotedValue', align: 'right', render: (v) => formatMoney(v, currency) },
            { title: `Accepted (${currency})`, dataIndex: 'acceptedValue', align: 'right', render: (v) => formatMoney(v, currency) },
          ]} />
      ) : max === 0 ? (
        <div className="muted" style={{ height: H, display: 'grid', placeItems: 'center' }}>No issued quotations in the last 12 months</div>
      ) : (
        <div style={{ position: 'relative' }}>
          <svg viewBox={`0 0 ${width} ${H + PAD_BOTTOM}`} width="100%" role="img" aria-label={`Quoted value per month in ${currency}`}>
            <line x1={PAD_LEFT} x2={width} y1={H} y2={H} stroke="#d9d9d9" strokeWidth={1} />
            {points.map((p, i) => {
              const h = max === 0 ? 0 : (values[i] / max) * (H - 16)
              const x = PAD_LEFT + i * slot + (slot - barW) / 2
              return (
                <g key={p.month} onMouseEnter={() => setHover(i)} onMouseLeave={() => setHover(null)}>
                  <rect x={PAD_LEFT + i * slot} y={0} width={slot} height={H} fill="transparent" />
                  {h > 0 && (
                    <path
                      d={`M${x},${H} V${H - h + Math.min(4, h)} q0,-${Math.min(4, h)} ${Math.min(4, barW / 2)},-${Math.min(4, h)} H${x + barW - Math.min(4, barW / 2)} q${Math.min(4, barW / 2)},0 ${Math.min(4, barW / 2)},${Math.min(4, h)} V${H} Z`}
                      fill={BAR} opacity={hover === null || hover === i ? 1 : 0.55}
                    />
                  )}
                  <text x={PAD_LEFT + i * slot + slot / 2} y={H + 15} textAnchor="middle" fontSize={10} fill="#8c8c8c">{label(p.month)}</text>
                </g>
              )
            })}
          </svg>
          {hover !== null && (
            <div style={{
              position: 'absolute', top: 0, left: `${((PAD_LEFT + hover * slot + slot / 2) / width) * 100}%`, transform: 'translateX(-50%)',
              background: '#fff', border: '1px solid #e5e5e5', borderRadius: 6, padding: '6px 10px', fontSize: 12, pointerEvents: 'none',
              boxShadow: '0 2px 8px rgba(0,0,0,.08)', whiteSpace: 'nowrap',
            }}>
              <b>{label(points[hover].month)}</b>
              <div>Quoted: {formatMoney(points[hover].quotedValue, currency)}</div>
              <div>Accepted: {formatMoney(points[hover].acceptedValue, currency)}</div>
              <div className="muted">{points[hover].created} created · {points[hover].accepted} accepted</div>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
