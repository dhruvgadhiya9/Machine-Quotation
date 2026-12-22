import { Card, Col, Descriptions, Row, Space, Table, Tag, Typography } from 'antd'
import { TAX_TREATMENT_LABELS, SUPPLY_TYPES, type QuotationItem, type QuotationVersion } from '../../api/types'
import { formatDate, formatMoney, formatNumber, stateName } from '../../utils/format'

const kindLabel = { MACHINE: 'Machine', ACCESSORY: 'Accessory', CHARGE: 'Charge' } as const

/** Totals block. All figures come from the backend calculation. */
export function TotalsCard({ version, compact }: { version: Pick<QuotationVersion, 'totals' | 'currency' | 'taxTreatment'>; compact?: boolean }) {
  const t = version.totals
  const c = version.currency
  const row = (label: string, value: string, strong?: boolean, hidden?: boolean) =>
    hidden ? null : (
      <div style={{ display: 'flex', justifyContent: 'space-between', padding: '3px 0', fontWeight: strong ? 600 : undefined }}>
        <span className={strong ? undefined : 'muted'}>{label}</span>
        <span>{formatMoney(value, c)}</span>
      </div>
    )
  const discount = Number(t.totalDiscount) > 0
  return (
    <Card size={compact ? 'small' : undefined} title="Totals" extra={<Tag>{TAX_TREATMENT_LABELS[version.taxTreatment]}</Tag>}>
      {row('Sub total', t.subTotal)}
      {row('Item discounts', `-${t.itemDiscountTotal}`, false, Number(t.itemDiscountTotal) === 0)}
      {row('Document discount', `-${t.documentDiscountTotal}`, false, Number(t.documentDiscountTotal) === 0)}
      {row('Taxable value', t.taxableAmount, discount)}
      {row('CGST', t.cgstTotal, false, Number(t.cgstTotal) === 0)}
      {row('SGST', t.sgstTotal, false, Number(t.sgstTotal) === 0)}
      {row('IGST', t.igstTotal, false, Number(t.igstTotal) === 0)}
      {row('Round off', t.roundOff, false, Number(t.roundOff) === 0)}
      <div style={{ borderTop: '1px solid #e2e8f0', marginTop: 6, paddingTop: 8, display: 'flex', justifyContent: 'space-between', fontSize: 18, fontWeight: 700 }}>
        <span>Grand total</span>
        <span>{formatMoney(t.grandTotal, c)}</span>
      </div>
      <Typography.Text type="secondary" style={{ fontSize: 12 }}>{t.amountInWords}</Typography.Text>
    </Card>
  )
}

export function taxCell(it: QuotationItem, currency: string) {
  if (Number(it.igstAmount) > 0) return <>{formatMoney(it.igstAmount, currency)}<div className="muted">IGST {Number(it.igstRate)}%</div></>
  if (Number(it.cgstAmount) > 0 || Number(it.sgstAmount) > 0)
    return <>{formatMoney(it.cgstAmount, currency)} + {formatMoney(it.sgstAmount, currency)}<div className="muted">CGST {Number(it.cgstRate)}% + SGST {Number(it.sgstRate)}%</div></>
  return <span className="muted">{it.gstClassification === 'TAXABLE' ? 'Nil' : it.gstClassification.replace('_', ' ').toLowerCase()}</span>
}

export function QuotationView({ version, showInternal }: { version: QuotationVersion; showInternal?: boolean }) {
  const v = version
  const c = v.currency
  const terms: [string, string | undefined][] = [
    ['Payment terms', v.paymentTerms],
    ['Delivery terms', v.deliveryTerms],
    ['Warranty', v.warrantyTerms],
    ['Installation', v.installationTerms],
    ['Validity', v.validityTerms],
    ['Other conditions', v.otherConditions],
    ['Notes', v.customerNotes],
  ]
  return (
    <Space orientation="vertical" size={16} style={{ width: '100%' }}>
      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card size="small" title="Customer">
            <Typography.Text strong>{v.customerName}</Typography.Text>
            {v.customerCode && <span className="muted"> · {v.customerCode}</span>}
            <div>{[v.customerContactPerson, v.customerMobile, v.customerEmail].filter(Boolean).join(' · ')}</div>
            {v.customerGstin && <div>GSTIN {v.customerGstin}</div>}
            <Row gutter={12} style={{ marginTop: 8 }}>
              <Col span={12}><div className="muted">Billing address</div><div style={{ whiteSpace: 'pre-line' }}>{v.billingAddress ?? '—'}</div></Col>
              <Col span={12}><div className="muted">Shipping address</div><div style={{ whiteSpace: 'pre-line' }}>{v.shippingAddress ?? 'Same as billing'}</div></Col>
            </Row>
          </Card>
        </Col>
        <Col xs={24} lg={12}>
          <Card size="small" title="Quotation">
            <Descriptions column={2} size="small">
              <Descriptions.Item label="Date">{formatDate(v.quotationDate)}</Descriptions.Item>
              <Descriptions.Item label="Valid until">{formatDate(v.validUntil)}</Descriptions.Item>
              <Descriptions.Item label="Supply">{SUPPLY_TYPES.find((s) => s.value === v.supplyType)?.label}</Descriptions.Item>
              <Descriptions.Item label="Place of supply">{v.placeOfSupplyStateCode ? `${stateName(v.placeOfSupplyStateCode) ?? ''} (${v.placeOfSupplyStateCode})` : '—'}</Descriptions.Item>
              <Descriptions.Item label="Currency">{c}</Descriptions.Item>
              <Descriptions.Item label="Version">V{v.versionNo}{v.locked && ' · issued'}</Descriptions.Item>
              {v.subject && <Descriptions.Item label="Subject" span={2}>{v.subject}</Descriptions.Item>}
              {v.reference && <Descriptions.Item label="Reference" span={2}>{v.reference}</Descriptions.Item>}
            </Descriptions>
          </Card>
        </Col>
      </Row>

      <Card size="small" title="Items">
        <Table<QuotationItem>
          size="small"
          rowKey="lineNo"
          pagination={false}
          dataSource={v.items}
          scroll={{ x: 960 }}
          expandable={{
            rowExpandable: (r) => r.specifications.length > 0 || !!r.description,
            expandedRowRender: (r) => (
              <Row gutter={16}>
                {r.description && <Col xs={24} md={10}><div style={{ whiteSpace: 'pre-wrap' }}>{r.description}</div></Col>}
                {r.specifications.length > 0 && (
                  <Col xs={24} md={14}>
                    <Descriptions size="small" column={2} bordered>
                      {r.specifications.map((s) => <Descriptions.Item key={s.label} label={s.label}>{s.value}</Descriptions.Item>)}
                    </Descriptions>
                    {!r.showSpecs && <span className="muted">Specifications hidden in the PDF for this line</span>}
                  </Col>
                )}
              </Row>
            ),
          }}
          columns={[
            { title: '#', dataIndex: 'lineNo', width: 40 },
            {
              title: 'Item',
              render: (_, r) => (
                <>
                  <div>{r.name} <Tag style={{ marginLeft: 4 }}>{kindLabel[r.itemType]}</Tag></div>
                  <div className="muted">{[r.itemCode, r.brand, r.modelNumber, r.hsnCode && `HSN ${r.hsnCode}`, r.warrantyText && `Warranty ${r.warrantyText}`].filter(Boolean).join(' · ')}</div>
                </>
              ),
            },
            { title: 'Qty', align: 'right', render: (_, r) => `${formatNumber(r.quantity, 3)} ${r.unit}` },
            { title: 'Rate', align: 'right', render: (_, r) => <>{formatMoney(r.unitPrice, c)}{r.pricingType === 'TAX_INCLUSIVE' && <div className="muted">incl. GST</div>}</> },
            { title: 'Discount', align: 'right', render: (_, r) => Number(r.itemDiscountAmount) + Number(r.documentDiscountAmount) > 0 ? formatMoney(Number(r.itemDiscountAmount) + Number(r.documentDiscountAmount), c) : '—' },
            { title: 'Taxable', align: 'right', render: (_, r) => formatMoney(r.taxableAmount, c) },
            { title: 'GST', align: 'right', render: (_, r) => taxCell(r, c) },
            { title: 'Total', align: 'right', render: (_, r) => <strong>{formatMoney(r.totalAmount, c)}</strong> },
          ]}
        />
      </Card>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={14}>
          {v.taxSummary.length > 0 && Number(v.totals.totalTax) > 0 && (
            <Card size="small" title="Tax summary" style={{ marginBottom: 16 }}>
              <Table size="small" pagination={false} rowKey={(r) => `${r.hsnCode}-${r.rate}`} dataSource={v.taxSummary}
                columns={[
                  { title: 'HSN/SAC', dataIndex: 'hsnCode', render: (h) => h ?? '—' },
                  { title: 'Rate', dataIndex: 'rate', render: (r) => `${Number(r)}%` },
                  { title: 'Taxable', dataIndex: 'taxableAmount', align: 'right', render: (x) => formatMoney(x, c) },
                  { title: 'CGST', dataIndex: 'cgst', align: 'right', render: (x) => formatMoney(x, c) },
                  { title: 'SGST', dataIndex: 'sgst', align: 'right', render: (x) => formatMoney(x, c) },
                  { title: 'IGST', dataIndex: 'igst', align: 'right', render: (x) => formatMoney(x, c) },
                ]} />
            </Card>
          )}
          <Card size="small" title="Terms & conditions">
            <Descriptions column={1} size="small">
              {terms.filter(([, val]) => val).map(([label, val]) => (
                <Descriptions.Item key={label} label={label}><span style={{ whiteSpace: 'pre-wrap' }}>{val}</span></Descriptions.Item>
              ))}
              {showInternal && v.internalNotes && <Descriptions.Item label="Internal notes"><Tag color="orange">Internal</Tag><span style={{ whiteSpace: 'pre-wrap' }}>{v.internalNotes}</span></Descriptions.Item>}
            </Descriptions>
            {terms.every(([, val]) => !val) && <span className="muted">No terms entered</span>}
          </Card>
        </Col>
        <Col xs={24} lg={10}><TotalsCard version={v} /></Col>
      </Row>
    </Space>
  )
}
