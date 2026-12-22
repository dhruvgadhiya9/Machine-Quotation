import React, { useState } from 'react';
import { Alert, FlatList, Linking, RefreshControl, Text, TextInput, View } from 'react-native';
import { api, ApiError, errorMessage, type Page } from '../api/client';
import type { Customer, CustomerSummary, QuotationSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useNav } from '../nav/Navigator';
import { Button, Card, Chips, Empty, ErrorView, Field, ListItem, Loading, Row, Screen, StatusBadge, styles } from '../ui/components';
import { colors } from '../ui/theme';
import { formatMoney } from '../utils/format';
import { useLoad } from '../utils/useLoad';

export function CustomerListScreen() {
  const nav = useNav();
  const { can } = useAuth();
  const [q, setQ] = useState('');
  const [search, setSearch] = useState('');
  const { data, error, loading, reload } = useLoad(() => api.get<Page<CustomerSummary>>('/customers', { q: search, size: 50 }), [search]);
  return (
    <View style={styles.flex}>
      <TextInput style={styles.search} placeholder="Search name, mobile, GSTIN" placeholderTextColor={colors.muted} value={q}
        onChangeText={setQ} onSubmitEditing={() => setSearch(q.trim())} returnKeyType="search" />
      {error ? <ErrorView message={error} onRetry={reload} /> : (
        <FlatList
          data={data?.content ?? []}
          keyExtractor={(c) => String(c.id)}
          refreshControl={<RefreshControl refreshing={loading} onRefresh={reload} />}
          ListEmptyComponent={!loading ? <Empty text="No customers found" /> : undefined}
          renderItem={({ item }) => (
            <ListItem title={item.companyName} subtitle={[item.contactPerson, item.city, item.mobile].filter(Boolean).join(' · ')}
              right={item.status === 'INACTIVE' ? <Text style={styles.muted}>Inactive</Text> : undefined}
              onPress={() => nav.push({ name: 'CustomerDetail', id: item.id })} />
          )}
          ListFooterComponent={can('CREATE_CUSTOMERS') ? <View style={styles.padded}><Button title="New customer" onPress={() => nav.push({ name: 'CustomerForm' })} /></View> : undefined}
        />
      )}
    </View>
  );
}

export function CustomerDetailScreen({ id }: { id: number }) {
  const nav = useNav();
  const { can } = useAuth();
  const { data: c, error, loading, reload } = useLoad(() => api.get<Customer>(`/customers/${id}`), [id]);
  const quotations = useLoad(
    () => (can('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS') ? api.get<Page<QuotationSummary>>(`/customers/${id}/quotations`, { size: 20 }) : Promise.resolve(undefined)),
    [id],
  );
  if (loading && !c) return <Loading />;
  if (error || !c) return <ErrorView message={error ?? 'Not found'} onRetry={reload} />;
  return (
    <Screen>
      <Card>
        <Text style={styles.h1}>{c.companyName}</Text>
        <Text style={styles.muted}>{c.customerCode}{c.status === 'INACTIVE' ? ' · inactive' : ''}</Text>
        <Row label="Contact" value={c.contactPerson} />
        <Row label="Mobile" value={c.mobile} />
        <Row label="Email" value={c.email} />
        <Row label="GSTIN" value={c.gstin} />
        <Row label="Location" value={[c.city, c.state].filter(Boolean).join(', ') || undefined} />
        <View style={{ flexDirection: 'row', gap: 8, marginTop: 8 }}>
          {c.mobile ? <View style={styles.flex}><Button small variant="secondary" title="Call" onPress={() => Linking.openURL(`tel:${c.mobile}`)} /></View> : null}
          {c.email ? <View style={styles.flex}><Button small variant="secondary" title="Email" onPress={() => Linking.openURL(`mailto:${c.email}`)} /></View> : null}
        </View>
      </Card>
      {c.addresses.length ? (
        <Card title="Addresses">
          {c.addresses.map((a) => <View key={a.id} style={{ marginBottom: 8 }}><Text style={styles.itemTitle}>{a.label || a.addressType}{a.defaultAddress ? ' (default)' : ''}</Text><Text style={styles.text}>{a.formatted}</Text></View>)}
        </Card>
      ) : null}
      {c.contacts.length ? (
        <Card title="Contacts">
          {c.contacts.map((p) => <Row key={p.id} label={`${p.name}${p.designation ? `, ${p.designation}` : ''}`} value={p.mobile ?? p.email} />)}
        </Card>
      ) : null}
      {can('CREATE_QUOTATIONS') && c.status === 'ACTIVE' ? <Button title="New quotation for this customer" onPress={() => nav.push({ name: 'QuotationBuilder', customerId: c.id })} /> : null}
      {quotations.data ? (
        <Card title="Quotations" style={{ paddingHorizontal: 0 }}>
          {quotations.data.content.length === 0 ? <Empty text="No quotations yet" /> : quotations.data.content.map((q) => (
            <ListItem key={q.id} title={q.quotationNumber} subtitle={formatMoney(q.grandTotal, q.currency)} right={<StatusBadge status={q.status} />}
              onPress={() => nav.push({ name: 'QuotationDetail', id: q.id })} />
          ))}
        </Card>
      ) : null}
    </Screen>
  );
}

const TYPES = ['MANUFACTURER', 'TRADER', 'DEALER', 'EXPORTER', 'INSTITUTION', 'INDIVIDUAL', 'OTHER'] as const;
type CustomerType = (typeof TYPES)[number];

export function CustomerFormScreen() {
  const nav = useNav();
  const [form, setForm] = useState({ companyName: '', contactPerson: '', mobile: '', email: '', gstin: '', city: '', state: '', stateCode: '', pincode: '', line1: '' });
  const [type, setType] = useState<CustomerType>('MANUFACTURER');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const set = (k: keyof typeof form) => (v: string) => setForm((f) => ({ ...f, [k]: v }));

  const save = async (confirmDuplicate = false) => {
    if (!form.companyName.trim()) return setErrors({ companyName: 'Enter the customer name' });
    setSaving(true);
    setErrors({});
    const blank = (s: string) => (s.trim() ? s.trim() : undefined);
    try {
      const created = await api.post<Customer>('/customers', {
        customerType: type, companyName: form.companyName.trim(), contactPerson: blank(form.contactPerson), mobile: blank(form.mobile),
        email: blank(form.email), gstin: blank(form.gstin.toUpperCase()), city: blank(form.city), state: blank(form.state),
        stateCode: blank(form.stateCode), pincode: blank(form.pincode), country: 'India', countryCode: 'IN', confirmDuplicate,
        contacts: form.contactPerson.trim() ? [{ name: form.contactPerson.trim(), mobile: blank(form.mobile), email: blank(form.email), primary: true }] : [],
        addresses: form.line1.trim() ? [{ addressType: 'BILLING', line1: form.line1.trim(), city: blank(form.city), state: blank(form.state), stateCode: blank(form.stateCode), pincode: blank(form.pincode), country: 'India', countryCode: 'IN', defaultAddress: true }] : [],
      });
      nav.replace({ name: 'CustomerDetail', id: created.id });
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) {
        Alert.alert('Possible duplicate', e.message, [{ text: 'Cancel', style: 'cancel' }, { text: 'Save anyway', onPress: () => save(true) }]);
      } else if (e instanceof ApiError && e.fieldErrors.length) {
        setErrors(Object.fromEntries(e.fieldErrors.map((f) => [f.field.replace(/^addresses\[0\]\./, ''), f.message])));
      } else {
        Alert.alert('Could not save', errorMessage(e));
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <Screen>
      <Card>
        <Field label="Customer / company name *" value={form.companyName} onChangeText={set('companyName')} error={errors.companyName} />
        <Text style={styles.label}>Type</Text>
        <Chips options={TYPES.map((t) => ({ value: t, label: t.charAt(0) + t.slice(1).toLowerCase() }))} value={type} onChange={setType} />
        <Field label="Contact person" value={form.contactPerson} onChangeText={set('contactPerson')} error={errors.contactPerson} />
        <Field label="Mobile" value={form.mobile} onChangeText={set('mobile')} keyboardType="phone-pad" error={errors.mobile} />
        <Field label="Email" value={form.email} onChangeText={set('email')} keyboardType="email-address" autoCapitalize="none" error={errors.email} />
        <Field label="GSTIN" value={form.gstin} onChangeText={set('gstin')} autoCapitalize="characters" error={errors.gstin} />
        <Field label="Address" value={form.line1} onChangeText={set('line1')} error={errors.line1} />
        <Field label="City" value={form.city} onChangeText={set('city')} error={errors.city} />
        <Field label="State" value={form.state} onChangeText={set('state')} error={errors.state} />
        <Field label="GST state code (2 digits, e.g. 24 Gujarat)" value={form.stateCode} onChangeText={set('stateCode')} keyboardType="number-pad" maxLength={2} error={errors.stateCode} />
        <Field label="PIN code" value={form.pincode} onChangeText={set('pincode')} keyboardType="number-pad" error={errors.pincode} />
        <Button title="Save customer" loading={saving} onPress={() => save(false)} />
      </Card>
    </Screen>
  );
}
