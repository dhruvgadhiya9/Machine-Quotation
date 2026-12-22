import React from 'react';
import { RefreshControl, ScrollView, Text, View } from 'react-native';
import { api } from '../api/client';
import type { DashboardData } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useNav } from '../nav/Navigator';
import { Button, Card, Empty, ErrorView, ListItem, Loading, StatusBadge, styles } from '../ui/components';
import { formatDate, formatMoney } from '../utils/format';
import { useLoad } from '../utils/useLoad';

function Amounts({ values, currency }: { values: { currency: string; amount: string }[]; currency: string }) {
  if (!values.length) return <Text style={styles.h1}>{formatMoney('0', currency)}</Text>;
  return <>{values.map((v) => <Text key={v.currency} style={[styles.h1, { fontSize: 18 }]}>{formatMoney(v.amount, v.currency)}</Text>)}</>;
}

export function DashboardScreen() {
  const { user, can } = useAuth();
  const nav = useNav();
  const canView = can('VIEW_ALL_QUOTATIONS', 'VIEW_OWN_QUOTATIONS');
  const { data, error, loading, reload } = useLoad(() => (canView ? api.get<DashboardData>('/dashboard') : Promise.resolve(undefined)), [canView]);

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.padded} refreshControl={<RefreshControl refreshing={loading && !!data} onRefresh={reload} />}>
      <Text style={styles.h1}>Hello, {user?.fullName}</Text>
      <Text style={[styles.muted, { marginBottom: 12 }]}>{user?.company.name} · last 30 days{data && !data.companyWide ? ' · your quotations' : ''}</Text>
      {can('CREATE_QUOTATIONS') ? <Button title="New quotation" onPress={() => nav.push({ name: 'QuotationBuilder' })} /> : null}
      {!canView ? <Empty text="Use the tabs below to browse the catalogue and customers." /> : loading && !data ? <Loading /> : error ? <ErrorView message={error} onRetry={reload} /> : data ? (
        <View style={styles.spaceTop}>
          <View style={{ flexDirection: 'row', gap: 12 }}>
            <Card style={{ flex: 1 }}><Text style={styles.muted}>Created</Text><Text style={styles.h1}>{data.kpis.created}</Text><Text style={styles.muted}>{data.kpis.quoted} issued</Text></Card>
            <Card style={{ flex: 1 }}><Text style={styles.muted}>Win rate</Text><Text style={styles.h1}>{data.kpis.winRatePercent == null ? '—' : `${data.kpis.winRatePercent}%`}</Text><Text style={styles.muted}>{data.kpis.accepted} accepted</Text></Card>
          </View>
          <Card><Text style={styles.muted}>Quoted value (issued)</Text><Amounts values={data.kpis.quotedValue} currency={data.primaryCurrency} /></Card>
          <Card><Text style={styles.muted}>Open with customers</Text><Amounts values={data.kpis.openPipeline} currency={data.primaryCurrency} /></Card>
          {data.kpis.pendingApprovals > 0 ? (
            <Card>
              <Text style={styles.text}>{data.kpis.pendingApprovals} quotation(s) waiting for {can('APPROVE_QUOTATIONS') ? 'your approval' : 'approval'}</Text>
              {can('APPROVE_QUOTATIONS') ? <Button small variant="secondary" title="Open approvals" onPress={() => nav.push({ name: 'Approvals' })} /> : null}
            </Card>
          ) : null}
          <Card title="Expiring in 7 days" style={{ paddingHorizontal: 0 }}>
            {data.expiringSoon.length === 0 ? <Empty text="Nothing expiring soon" /> : data.expiringSoon.map((q) => (
              <ListItem key={q.id} title={q.quotationNumber} subtitle={`${q.customerName} · valid until ${formatDate(q.validUntil)}`}
                right={<Text style={styles.text}>{formatMoney(q.grandTotal, q.currency)}</Text>} onPress={() => nav.push({ name: 'QuotationDetail', id: q.id })} />
            ))}
          </Card>
          <Card title="Recently updated" style={{ paddingHorizontal: 0 }}>
            {data.recent.length === 0 ? <Empty text="No quotations yet" /> : data.recent.map((q) => (
              <ListItem key={q.id} title={q.quotationNumber} subtitle={`${q.customerName} · ${formatMoney(q.grandTotal, q.currency)}`}
                right={<StatusBadge status={q.status} />} onPress={() => nav.push({ name: 'QuotationDetail', id: q.id })} />
            ))}
          </Card>
        </View>
      ) : null}
    </ScrollView>
  );
}
