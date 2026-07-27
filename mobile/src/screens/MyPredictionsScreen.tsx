import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { colors } from '../theme/colors';
import { couponService } from '../services/couponService';
import { demoService, type DemoStatus } from '../services/demoService';
import type { Coupon, CouponSelection, PredictionPick } from '../types';

type TabKey = 'pending' | 'won' | 'lost';

function pickLabel(pick: PredictionPick) {
  return pick === 'H' ? '1' : pick === 'D' ? 'X' : '2';
}

function contextLabel(c: Coupon) {
  if (c.context === 'GLOBAL') return 'Global Lig';
  if (c.context === 'PRIVATE_LEAGUE') return 'Özel Lig';
  return 'Açık Lig';
}

function formatDate(iso: string) {
  return new Date(iso).toLocaleString('tr-TR', {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function isPending(c: Coupon) {
  return c.status !== 'SCORED';
}

function isWon(c: Coupon) {
  return c.status === 'SCORED' && (c.won === true || (c.won == null && c.totalPoints > 0));
}

function isLost(c: Coupon) {
  return c.status === 'SCORED' && !isWon(c);
}

function SelectionLine({ sel }: { sel: CouponSelection }) {
  const pick = pickLabel(sel.pick);
  const score =
    sel.predictedHomeScore != null && sel.predictedAwayScore != null
      ? ` (${sel.predictedHomeScore}-${sel.predictedAwayScore})`
      : '';

  let resultSuffix = '';
  if (sel.scored) {
    resultSuffix = sel.points > 0 ? ' ✓' : ' ✗';
  }

  return (
    <Text style={[styles.selectionLine, sel.scored && sel.points === 0 && styles.selectionLost]}>
      {sel.homeTeam} vs {sel.awayTeam} → {pick}
      {score}
      {resultSuffix}
    </Text>
  );
}

function CouponCard({ item }: { item: Coupon }) {
  const pending = isPending(item);
  const won = isWon(item);

  return (
    <View style={styles.card}>
      <View style={styles.cardHeader}>
        <View style={{ flex: 1 }}>
          <Text style={styles.cardTitle}>{contextLabel(item)}</Text>
          <Text style={styles.cardLeague}>{item.leagueName}</Text>
          <Text style={styles.cardDate}>{formatDate(item.createdAt)}</Text>
        </View>
        {pending ? (
          <View style={[styles.statusBadge, styles.pendingBadge]}>
            <Text style={[styles.statusText, { color: colors.textMuted }]}>
              {item.scoredCount}/{item.selectionsCount}
            </Text>
          </View>
        ) : won ? (
          <View style={[styles.statusBadge, styles.wonBadge]}>
            <Text style={[styles.statusText, { color: colors.success }]}>Kazandı</Text>
          </View>
        ) : (
          <View style={[styles.statusBadge, styles.lostBadge]}>
            <Text style={[styles.statusText, { color: colors.danger }]}>Kaybetti</Text>
          </View>
        )}
      </View>

      <View style={styles.metaRow}>
        <Text style={styles.metaChip}>{item.stakeAmount} kredi</Text>
        <Text style={styles.metaChip}>{item.selectionsCount} maç</Text>
        {won && <Text style={[styles.metaChip, styles.pointsChip]}>+{item.totalPoints} puan</Text>}
      </View>

      {pending && item.scoredCount > 0 && (
        <Text style={styles.hint}>Tüm maçlar tutmalı — bir maç yanlışsa kupon kaybeder</Text>
      )}

      {item.selections?.length > 0 && (
        <View style={styles.selectionsBox}>
          {item.selections.map((sel) => (
            <SelectionLine key={sel.id} sel={sel} />
          ))}
        </View>
      )}
    </View>
  );
}

const TABS: { key: TabKey; label: string }[] = [
  { key: 'pending', label: 'Bekleyen' },
  { key: 'won', label: 'Kazanan' },
  { key: 'lost', label: 'Kaybeden' },
];

const EMPTY_MESSAGES: Record<TabKey, string> = {
  pending: 'Sonuç bekleyen kupon yok.',
  won: 'Kazanan kupon yok.',
  lost: 'Kaybeden kupon yok.',
};

export function MyPredictionsScreen() {
  const [coupons, setCoupons] = useState<Coupon[]>([]);
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [activeTab, setActiveTab] = useState<TabKey>('pending');

  const load = useCallback(async () => {
    try {
      const [couponRes, demoRes] = await Promise.all([
        couponService.history(),
        demoService.status(),
      ]);
      setCoupons(couponRes.data);
      setDemoStatus(demoRes.data);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 8000);
    return () => clearInterval(interval);
  }, [load]);

  const filtered = useMemo(() => {
    if (activeTab === 'pending') return coupons.filter(isPending);
    if (activeTab === 'won') return coupons.filter(isWon);
    return coupons.filter(isLost);
  }, [coupons, activeTab]);

  const counts = useMemo(
    () => ({
      pending: coupons.filter(isPending).length,
      won: coupons.filter(isWon).length,
      lost: coupons.filter(isLost).length,
    }),
    [coupons]
  );

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <Text style={styles.title}>Oynadığım Kuponlar</Text>
      <Text style={styles.subtitle}>Son 7 gün · Tüm maçlar tutmalı</Text>

      {demoStatus?.enabled && (
        <View style={styles.banner}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      <View style={styles.tabRow}>
        {TABS.map((tab) => {
          const count = counts[tab.key];
          const active = activeTab === tab.key;
          return (
            <TouchableOpacity
              key={tab.key}
              style={[styles.tab, active && styles.tabActive]}
              onPress={() => setActiveTab(tab.key)}
            >
              <Text style={[styles.tabText, active && styles.tabTextActive]}>
                {tab.label}
                {count > 0 ? ` (${count})` : ''}
              </Text>
            </TouchableOpacity>
          );
        })}
      </View>

      <FlatList
        data={filtered}
        keyExtractor={(c) => String(c.id)}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              load();
            }}
          />
        }
        ListEmptyComponent={<Text style={styles.empty}>{EMPTY_MESSAGES[activeTab]}</Text>}
        contentContainerStyle={filtered.length === 0 ? styles.emptyList : styles.listContent}
        renderItem={({ item }) => <CouponCard item={item} />}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 16, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  title: { fontSize: 22, fontWeight: '700', color: colors.text },
  subtitle: { color: colors.textMuted, marginBottom: 12, marginTop: 4 },
  banner: {
    backgroundColor: colors.warningBg,
    padding: 10,
    borderRadius: 8,
    marginBottom: 12,
  },
  bannerText: { textAlign: 'center', fontWeight: '600', color: colors.warning },
  tabRow: {
    flexDirection: 'row',
    gap: 8,
    marginBottom: 14,
  },
  tab: {
    flex: 1,
    paddingVertical: 10,
    borderRadius: 8,
    backgroundColor: colors.card,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
  },
  tabActive: {
    backgroundColor: colors.primary,
    borderColor: colors.primary,
  },
  tabText: { fontSize: 12, fontWeight: '600', color: colors.textMuted },
  tabTextActive: { color: '#fff' },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 32 },
  emptyList: { flexGrow: 1 },
  listContent: { paddingBottom: 24 },
  card: {
    backgroundColor: colors.card,
    borderRadius: 12,
    padding: 14,
    marginBottom: 12,
    borderWidth: 1,
    borderColor: colors.border,
  },
  cardHeader: { flexDirection: 'row', alignItems: 'flex-start', gap: 8 },
  cardTitle: { fontWeight: '700', fontSize: 16, color: colors.text },
  cardLeague: { color: colors.textMuted, fontSize: 13, marginTop: 2 },
  cardDate: { color: colors.textLight, fontSize: 12, marginTop: 4 },
  statusBadge: { borderRadius: 8, paddingHorizontal: 10, paddingVertical: 6 },
  pendingBadge: { backgroundColor: colors.background },
  wonBadge: { backgroundColor: colors.successBg },
  lostBadge: { backgroundColor: '#ffebee' },
  statusText: { fontWeight: '700', fontSize: 12 },
  metaRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 12 },
  metaChip: {
    backgroundColor: colors.background,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: 6,
    fontSize: 12,
    fontWeight: '600',
    color: colors.textMuted,
    overflow: 'hidden',
  },
  pointsChip: { color: colors.success },
  hint: { marginTop: 10, fontSize: 11, color: colors.warning, fontStyle: 'italic' },
  selectionsBox: {
    marginTop: 12,
    paddingTop: 10,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    gap: 6,
  },
  selectionLine: { fontSize: 13, color: colors.text, lineHeight: 18 },
  selectionLost: { color: colors.danger },
});
