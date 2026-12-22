import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { BackHandler, Pressable, StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../ui/theme';

/** Minimal stack-per-tab navigator: no native navigation dependency, hardware back pops the stack. */
export type Route =
  | { name: 'Dashboard' }
  | { name: 'Quotations' }
  | { name: 'QuotationDetail'; id: number }
  | { name: 'QuotationBuilder'; id?: number; customerId?: number }
  | { name: 'Approvals' }
  | { name: 'Customers' }
  | { name: 'CustomerDetail'; id: number }
  | { name: 'CustomerForm' }
  | { name: 'Machines' }
  | { name: 'MachineDetail'; id: number }
  | { name: 'More' };

export type TabKey = 'home' | 'quotations' | 'customers' | 'machines' | 'more';

interface Nav {
  push: (r: Route) => void;
  pop: () => void;
  replace: (r: Route) => void;
  tab: TabKey;
}

const NavContext = createContext<Nav | null>(null);
export const useNav = () => {
  const n = useContext(NavContext);
  if (!n) throw new Error('useNav outside Navigator');
  return n;
};

const ROOTS: Record<TabKey, Route> = {
  home: { name: 'Dashboard' },
  quotations: { name: 'Quotations' },
  customers: { name: 'Customers' },
  machines: { name: 'Machines' },
  more: { name: 'More' },
};

export interface TabDef { key: TabKey; label: string; visible: boolean }

export function Navigator({ tabs, render, title }: {
  tabs: TabDef[];
  render: (r: Route) => React.ReactNode;
  title: (r: Route) => string;
}) {
  const insets = useSafeAreaInsets();
  const visible = tabs.filter((t) => t.visible);
  const [tab, setTab] = useState<TabKey>(visible[0]?.key ?? 'home');
  const [stacks, setStacks] = useState<Record<TabKey, Route[]>>({
    home: [ROOTS.home], quotations: [ROOTS.quotations], customers: [ROOTS.customers], machines: [ROOTS.machines], more: [ROOTS.more],
  });
  const stack = stacks[tab];
  const current = stack[stack.length - 1];

  const push = useCallback((r: Route) => setStacks((s) => ({ ...s, [tab]: [...s[tab], r] })), [tab]);
  const pop = useCallback(() => setStacks((s) => (s[tab].length > 1 ? { ...s, [tab]: s[tab].slice(0, -1) } : s)), [tab]);
  const replace = useCallback((r: Route) => setStacks((s) => ({ ...s, [tab]: [...s[tab].slice(0, -1), r] })), [tab]);

  useEffect(() => {
    const sub = BackHandler.addEventListener('hardwareBackPress', () => {
      if (stack.length > 1) {
        pop();
        return true;
      }
      if (tab !== visible[0]?.key) {
        setTab(visible[0].key);
        return true;
      }
      return false;
    });
    return () => sub.remove();
  }, [stack.length, pop, tab, visible]);

  const nav = useMemo(() => ({ push, pop, replace, tab }), [push, pop, replace, tab]);
  const key = `${tab}-${stack.length}-${JSON.stringify(current)}`;

  return (
    <NavContext.Provider value={nav}>
      <View style={[s.header, { paddingTop: insets.top + 8 }]}>
        {stack.length > 1 ? (
          <Pressable accessibilityRole="button" accessibilityLabel="Back" onPress={pop} hitSlop={12} style={s.back}>
            <Text style={s.backText}>‹</Text>
          </Pressable>
        ) : null}
        <Text style={s.title} numberOfLines={1}>{title(current)}</Text>
      </View>
      <View style={s.body} key={key}>{render(current)}</View>
      <View style={[s.tabs, { paddingBottom: insets.bottom }]}>
        {visible.map((t) => (
          <Pressable key={t.key} accessibilityRole="tab" accessibilityState={{ selected: t.key === tab }} style={s.tab}
            onPress={() => {
              if (t.key === tab) setStacks((st) => ({ ...st, [t.key]: [ROOTS[t.key]] }));
              setTab(t.key);
            }}>
            <View style={[s.tabMark, t.key === tab && s.tabMarkActive]} />
            <Text style={[s.tabText, t.key === tab && s.tabTextActive]}>{t.label}</Text>
          </Pressable>
        ))}
      </View>
    </NavContext.Provider>
  );
}

const s = StyleSheet.create({
  header: { backgroundColor: colors.primary, flexDirection: 'row', alignItems: 'center', paddingHorizontal: 12, paddingBottom: 12 },
  back: { paddingRight: 12 },
  backText: { color: colors.primaryText, fontSize: 30, lineHeight: 30 },
  title: { color: colors.primaryText, fontSize: 18, fontWeight: '700', flex: 1 },
  body: { flex: 1, backgroundColor: colors.background },
  tabs: { flexDirection: 'row', backgroundColor: colors.surface, borderTopWidth: StyleSheet.hairlineWidth, borderTopColor: colors.border },
  tab: { flex: 1, alignItems: 'center', paddingVertical: 8 },
  tabMark: { width: 24, height: 3, borderRadius: 2, marginBottom: 5, backgroundColor: 'transparent' },
  tabMarkActive: { backgroundColor: colors.primary },
  tabText: { fontSize: 12, color: colors.muted },
  tabTextActive: { color: colors.primary, fontWeight: '700' },
});
