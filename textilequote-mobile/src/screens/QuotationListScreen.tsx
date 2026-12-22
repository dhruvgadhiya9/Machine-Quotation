import React, { useState } from 'react';
import { FlatList, RefreshControl, Text, TextInput, View } from 'react-native';
import { api, type Page } from '../api/client';
import type { QuotationSummary } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { useNav } from '../nav/Navigator';
import { Button, Chips, Empty, ErrorView, ListItem, StatusBadge, styles } from '../ui/components';
import { colors } from '../ui/theme';
import { formatDate, formatMoney } from '../utils/format';
import { useLoad } from '../utils/useLoad';

const FILTERS = [
  { value: '', label: 'All' },
  { value: 'DRAFT', label: 'Drafts' },
  { value: 'PENDING_APPROVAL', label: 'Pending' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'ISSUED,SENT,VIEWED', label: 'With customer' },
  { value: 'ACCEPTED', label: 'Accepted' },
  { value: 'REJECTED,EXPIRED,CANCELLED', label: 'Closed' },
];

export function QuotationListScreen() {
  const nav = useNav();
  const { can } = useAuth();
  const [q, setQ] = useState('');
  const [search, setSearch] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<QuotationSummary[]>([]);
  const { data, error, loading, reload } = useLoad(async () => {
    const res = await api.get<Page<QuotationSummary>>('/quotations', { q: search, status, page, size: 20 });
    setItems((prev) => (page === 0 ? res.content : [...prev, ...res.content]));
    return res;
  }, [search, status, page]);

  const refresh = () => (page === 0 ? reload() : setPage(0));

  return (
    <View style={styles.flex}>
      <TextInput style={styles.search} placeholder="Search number or customer" placeholderTextColor={colors.muted} value={q}
        onChangeText={setQ} onSubmitEditing={() => { setPage(0); setSearch(q.trim()); }} returnKeyType="search" />
      <Chips options={FILTERS} value={status} onChange={(v) => { setPage(0); setStatus(v); }} />
      {error && !items.length ? <ErrorView message={error} onRetry={reload} /> : (
        <FlatList
          data={items}
          keyExtractor={(i) => String(i.id)}
          refreshControl={<RefreshControl refreshing={loading && page === 0} onRefresh={refresh} />}
          ListEmptyComponent={!loading ? <Empty text="No quotations found" /> : undefined}
          renderItem={({ item }) => (
            <ListItem title={`${item.quotationNumber}${item.currentVersionNo > 1 ? ` · V${item.currentVersionNo}` : ''}`}
              subtitle={`${item.customerName}\n${formatDate(item.quotationDate)} · ${item.createdBy.name}`}
              right={<View style={{ alignItems: 'flex-end', gap: 4 }}><Text style={styles.text}>{formatMoney(item.grandTotal, item.currency)}</Text><StatusBadge status={item.status} /></View>}
              onPress={() => nav.push({ name: 'QuotationDetail', id: item.id })} />
          )}
          ListFooterComponent={
            <View style={styles.padded}>
              {data && page + 1 < data.totalPages ? <Button variant="secondary" title="Load more" loading={loading} onPress={() => setPage(page + 1)} /> : null}
              {can('CREATE_QUOTATIONS') ? <Button title="New quotation" onPress={() => nav.push({ name: 'QuotationBuilder' })} /> : null}
            </View>
          }
        />
      )}
    </View>
  );
}
