import React, { useEffect, useRef, useState } from 'react';
import { Alert, Pressable, Text, TextInput, View } from 'react-native';
import { api, ApiError, errorMessage, type Page } from '../api/client';
import type { CustomerSummary, ItemRequest, MachineSummary, Quotation, QuotationDefaults, QuotationVersion } from '../api/types';
import { useNav } from '../nav/Navigator';
import { Button, Card, ErrorView, Field, ListItem, Loading, Row, Screen, styles } from '../ui/components';
import { colors } from '../ui/theme';
import { formatMoney, isDecimal } from '../utils/format';

interface Line extends ItemRequest {
  key: string;
  label: string;
  catalogue?: string;
  extra?: Record<string, unknown>;
}

type Version = QuotationVersion & Record<string, unknown>;

const KEEP_FIELDS = ['billingAddressId', 'shippingAddressId', 'subject', 'reference', 'quotationDate', 'currency', 'templateCode',
  'supplyType', 'documentDiscountType', 'documentDiscountValue', 'installationTerms', 'validityTerms', 'otherConditions',
  'customerNotes', 'internalNotes'];
const ITEM_FIELDS = ['description', 'hsnCode', 'unit', 'pricingType', 'gstClassification', 'gstRate', 'showSpecs', 'specifications'];

let keySeq = 0;
const nextKey = () => `l${++keySeq}`;

export function QuotationBuilderScreen({ id, customerId }: { id?: number; customerId?: number }) {
  const nav = useNav();
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [existing, setExisting] = useState<Quotation | null>(null);
  const [customer, setCustomer] = useState<{ id: number; name: string } | null>(null);
  const [lines, setLines] = useState<Line[]>([]);
  const [validUntil, setValidUntil] = useState('');
  const [paymentTerms, setPaymentTerms] = useState('');
  const [deliveryTerms, setDeliveryTerms] = useState('');
  const [warrantyTerms, setWarrantyTerms] = useState('');
  const [preview, setPreview] = useState<QuotationVersion | null>(null);
  const [previewError, setPreviewError] = useState<ApiError | null>(null);
  const [saving, setSaving] = useState(false);
  const [picker, setPicker] = useState<'customer' | 'machine' | null>(null);

  useEffect(() => {
    (async () => {
      try {
        if (id) {
          const q = await api.get<Quotation>(`/quotations/${id}`);
          if (!q.actions.canEdit) throw new Error('This quotation can no longer be edited.');
          const v = q.current as Version;
          setExisting(q);
          setCustomer({ id: v.customerId, name: v.customerName });
          setValidUntil(v.validUntil ?? '');
          setPaymentTerms(v.paymentTerms ?? '');
          setDeliveryTerms(v.deliveryTerms ?? '');
          setWarrantyTerms(v.warrantyTerms ?? '');
          setLines(v.items.map((i) => {
            const raw = i as unknown as Record<string, unknown>;
            return {
              key: nextKey(), label: i.name, itemType: i.itemType, machineId: i.machineId, accessoryId: i.accessoryId,
              chargeType: i.chargeType, name: i.name, quantity: i.quantity, unitPrice: i.unitPrice,
              discountType: i.discountType, discountValue: i.discountValue ?? undefined,
              extra: Object.fromEntries(ITEM_FIELDS.map((f) => [f, raw[f]])),
            };
          }));
        } else {
          const d = await api.get<QuotationDefaults>('/quotations/defaults');
          setValidUntil(d.validUntil);
          setPaymentTerms(d.paymentTerms ?? '');
          setDeliveryTerms(d.deliveryTerms ?? '');
          setWarrantyTerms(d.warrantyTerms ?? '');
          if (customerId) {
            const c = await api.get<CustomerSummary>(`/customers/${customerId}`);
            setCustomer({ id: c.id, name: c.companyName });
          }
        }
      } catch (e) {
        setLoadError(errorMessage(e));
      } finally {
        setLoading(false);
      }
    })();
  }, [id, customerId]);

  const buildRequest = () => {
    const base = existing ? (existing.current as Version) : null;
    const keep = base ? Object.fromEntries(KEEP_FIELDS.map((f) => [f, base[f]])) : {};
    return {
      ...keep,
      customerId: customer?.id,
      validUntil: validUntil || undefined,
      roundOff: base ? (base.roundOffEnabled as boolean | undefined) : undefined,
      paymentTerms: paymentTerms || undefined,
      deliveryTerms: deliveryTerms || undefined,
      warrantyTerms: warrantyTerms || undefined,
      items: lines.map(({ key: _k, label: _l, catalogue: _c, extra, ...item }) => ({
        ...(extra ?? {}),
        ...item,
        discountType: item.discountValue ? item.discountType ?? 'PERCENT' : 'NONE',
        discountValue: item.discountValue || undefined,
        unitPrice: item.unitPrice || undefined,
      })),
      version: existing?.version,
    };
  };

  // live preview: the server calculates every amount; newer requests win
  const seq = useRef(0);
  const requestJson = JSON.stringify(buildRequest());
  useEffect(() => {
    if (!customer || lines.length === 0) {
      setPreview(null);
      return;
    }
    const mine = ++seq.current;
    const t = setTimeout(async () => {
      try {
        const result = await api.post<QuotationVersion>('/quotations/calculate', JSON.parse(requestJson), existing ? { quotationId: existing.id } : undefined);
        if (mine === seq.current) { setPreview(result); setPreviewError(null); }
      } catch (e) {
        if (mine === seq.current) { setPreview(null); setPreviewError(e instanceof ApiError ? e : new ApiError(0, errorMessage(e))); }
      }
    }, 400);
    return () => clearTimeout(t);
  }, [requestJson, customer, lines.length, existing]);

  const lineError = (index: number) => previewError?.fieldErrors.filter((f) => f.field.startsWith(`items[${index}]`)).map((f) => f.message).join('\n');

  const update = (key: string, patch: Partial<Line>) => setLines((ls) => ls.map((l) => (l.key === key ? { ...l, ...patch } : l)));

  const save = async () => {
    if (!customer) return Alert.alert('Choose a customer');
    if (lines.length === 0) return Alert.alert('Add at least one machine');
    const bad = lines.find((l) => !isDecimal(l.quantity, 3) || (l.unitPrice && !isDecimal(l.unitPrice)) || (l.discountValue && !isDecimal(l.discountValue)));
    if (bad) return Alert.alert('Check the numbers', `${bad.label}: quantity, price and discount must be plain numbers (e.g. 2 or 150000.50).`);
    if (validUntil && !/^\d{4}-\d{2}-\d{2}$/.test(validUntil)) return Alert.alert('Valid until must look like 2026-12-31');
    setSaving(true);
    try {
      const body = buildRequest();
      const q = existing ? await api.put<Quotation>(`/quotations/${existing.id}`, body) : await api.post<Quotation>('/quotations', body);
      Alert.alert(existing ? 'Draft saved' : `Draft ${q.quotationNumber} created`);
      nav.replace({ name: 'QuotationDetail', id: q.id });
    } catch (e) {
      Alert.alert('Could not save', errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  if (loading) return <Loading />;
  if (loadError) return <ErrorView message={loadError} />;

  return (
    <Screen>
      <Card title="Customer">
        {customer ? <Row label={customer.name} value={existing ? undefined : <Button small variant="secondary" title="Change" onPress={() => setPicker('customer')} />} />
          : <Button title="Choose customer" onPress={() => setPicker('customer')} />}
        {picker === 'customer' ? <CustomerPicker onPick={(c) => { setCustomer({ id: c.id, name: c.companyName }); setPicker(null); }} /> : null}
      </Card>

      <Card title="Machines and items">
        {lines.map((l, index) => (
          <View key={l.key} style={{ borderBottomWidth: 0.5, borderBottomColor: colors.border, paddingVertical: 8 }}>
            <View style={{ flexDirection: 'row', justifyContent: 'space-between' }}>
              <Text style={[styles.itemTitle, styles.flex]}>{l.label}</Text>
              <Pressable accessibilityRole="button" hitSlop={10} onPress={() => setLines((ls) => ls.filter((x) => x.key !== l.key))}>
                <Text style={{ color: colors.danger }}>Remove</Text>
              </Pressable>
            </View>
            <View style={{ flexDirection: 'row', gap: 8 }}>
              <View style={styles.flex}><Field label="Qty" value={l.quantity} keyboardType="decimal-pad" onChangeText={(t) => update(l.key, { quantity: t })} /></View>
              <View style={{ flex: 2 }}><Field label="Unit price" value={l.unitPrice ?? ''} keyboardType="decimal-pad" placeholder={l.catalogue ? `Catalogue ${l.catalogue}` : ''} onChangeText={(t) => update(l.key, { unitPrice: t })} /></View>
              <View style={styles.flex}><Field label="Disc. %" value={l.discountType === 'FIXED' ? '' : l.discountValue ?? ''} editable={l.discountType !== 'FIXED'} keyboardType="decimal-pad" onChangeText={(t) => update(l.key, { discountType: 'PERCENT', discountValue: t })} /></View>
            </View>
            {l.discountType === 'FIXED' ? <Text style={styles.muted}>Fixed discount {l.discountValue} (edit on the web app)</Text> : null}
            {lineError(index) ? <Text style={styles.error}>{lineError(index)}</Text> : null}
            {preview?.items[index] ? <Row label="Line total" value={formatMoney(preview.items[index].totalAmount, preview.currency)} /> : null}
          </View>
        ))}
        <Button variant="secondary" title="Add machine" onPress={() => setPicker(picker === 'machine' ? null : 'machine')} />
        {picker === 'machine' ? (
          <MachinePicker onPick={(m) => {
            setLines((ls) => [...ls, { key: nextKey(), label: m.name, itemType: 'MACHINE', machineId: m.id, quantity: '1', catalogue: formatMoney(m.standardPrice, m.currency) }]);
            setPicker(null);
          }} />
        ) : null}
      </Card>

      <Card title="Terms">
        <Field label="Valid until (YYYY-MM-DD)" value={validUntil} onChangeText={setValidUntil} autoCapitalize="none" />
        <Field label="Payment terms" value={paymentTerms} onChangeText={setPaymentTerms} multiline />
        <Field label="Delivery terms" value={deliveryTerms} onChangeText={setDeliveryTerms} multiline />
        <Field label="Warranty terms" value={warrantyTerms} onChangeText={setWarrantyTerms} multiline />
      </Card>

      <Card title="Totals (calculated by the server)">
        {preview ? (
          <>
            <Row label="Taxable value" value={formatMoney(preview.totals.taxableAmount, preview.currency)} />
            <Row label="Tax" value={formatMoney(preview.totals.totalTax, preview.currency)} />
            <Row label="Grand total" value={formatMoney(preview.totals.grandTotal, preview.currency)} bold />
            <Text style={styles.muted}>{preview.totals.amountInWords}</Text>
          </>
        ) : previewError ? <Text style={styles.error}>{previewError.message}</Text>
          : <Text style={styles.muted}>Choose a customer and add a machine to see totals.</Text>}
      </Card>

      <Button title={existing ? 'Save draft' : 'Create draft'} loading={saving} onPress={save} />
    </Screen>
  );
}

function usePickerSearch<T>(path: string) {
  const [q, setQ] = useState('');
  const [items, setItems] = useState<T[]>([]);
  const [error, setError] = useState<string | null>(null);
  useEffect(() => {
    let live = true;
    const t = setTimeout(async () => {
      try {
        const res = await api.get<Page<T>>(path, { q: q.trim(), status: 'ACTIVE', size: 15 });
        if (live) { setItems(res.content); setError(null); }
      } catch (e) {
        if (live) setError(errorMessage(e));
      }
    }, 300);
    return () => { live = false; clearTimeout(t); };
  }, [q, path]);
  return { q, setQ, items, error };
}

function CustomerPicker({ onPick }: { onPick: (c: CustomerSummary) => void }) {
  const s = usePickerSearch<CustomerSummary>('/customers');
  return (
    <View style={styles.spaceTop}>
      <TextInput style={styles.input} autoFocus placeholder="Search customers" placeholderTextColor={colors.muted} value={s.q} onChangeText={s.setQ} />
      {s.error ? <Text style={styles.error}>{s.error}</Text> : null}
      {s.items.map((c) => <ListItem key={c.id} title={c.companyName} subtitle={[c.city, c.gstin].filter(Boolean).join(' · ')} onPress={() => onPick(c)} />)}
    </View>
  );
}

function MachinePicker({ onPick }: { onPick: (m: MachineSummary) => void }) {
  const s = usePickerSearch<MachineSummary>('/machines');
  return (
    <View style={styles.spaceTop}>
      <TextInput style={styles.input} autoFocus placeholder="Search machines" placeholderTextColor={colors.muted} value={s.q} onChangeText={s.setQ} />
      {s.error ? <Text style={styles.error}>{s.error}</Text> : null}
      {s.items.map((m) => (
        <ListItem key={m.id} title={m.name} subtitle={`${m.category.name}${m.brand ? ` · ${m.brand}` : ''}`}
          right={<Text style={styles.text}>{formatMoney(m.standardPrice, m.currency)}</Text>} onPress={() => onPick(m)} />
      ))}
    </View>
  );
}
