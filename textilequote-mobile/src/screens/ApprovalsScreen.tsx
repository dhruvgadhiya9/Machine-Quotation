import React from 'react';
import { FlatList, RefreshControl, Text, View } from 'react-native';
import { api, type Page } from '../api/client';
import type { Approval } from '../api/types';
import { useNav } from '../nav/Navigator';
import { Empty, ErrorView, ListItem, styles } from '../ui/components';
import { formatMoney } from '../utils/format';
import { useLoad } from '../utils/useLoad';

export function ApprovalsScreen() {
  const nav = useNav();
  const { data, error, loading, reload } = useLoad(() => api.get<Page<Approval>>('/approvals', { status: 'PENDING', size: 50 }), []);
  if (error) return <ErrorView message={error} onRetry={reload} />;
  return (
    <FlatList
      style={styles.screen}
      data={data?.content ?? []}
      keyExtractor={(a) => String(a.id)}
      refreshControl={<RefreshControl refreshing={loading} onRefresh={reload} />}
      ListEmptyComponent={!loading ? <Empty text="Nothing is waiting for approval" /> : undefined}
      renderItem={({ item }) => (
        <ListItem title={`${item.quotationNumber} · V${item.versionNo}`}
          subtitle={`${item.customerName}\nby ${item.submittedBy.name}${item.canDecide ? '' : ' · your own, someone else must decide'}`}
          right={<View><Text style={styles.text}>{formatMoney(item.grandTotal, item.currency)}</Text></View>}
          onPress={() => nav.push({ name: 'QuotationDetail', id: item.quotationId })} />
      )}
    />
  );
}
