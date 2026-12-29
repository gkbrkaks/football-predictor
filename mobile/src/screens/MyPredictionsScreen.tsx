import { useCallback, useMemo, useState } from 'react';
import { useFocusEffect } from '@react-navigation/native';
import {
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { displayMarketName } from '../utils/oddsLayout';
import { radius, spacing, useTheme } from '../theme';
import { couponService } from '../services/couponService';
import { demoService, type DemoStatus } from '../services/demoService';
import type { Coupon, CouponSelection, PredictionPick } from '../types';
import { EmptyState, LoadingScreen, SegmentedControl } from '../components/ui';

type TabKey = 'pending' | 'won' | 'lost';

function pickLabel(pick: PredictionPick) {
  return pick === 'H' ? '1' : pick === 'D' ? 'X' : '2';
}

function formatDate(iso: string, dateLocale: string) {
  return new Date(iso).toLocaleString(dateLocale, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });
}

function isPending(c: Coupon) {
  return c.status !== 'SCORED';
}

/** Server value, or the same calculation (open selections as won) when the server does not send it. */
function potentialPoints(c: Coupon): number {
  if (c.potentialPoints != null) return c.potentialPoints;
  let product = 1;
  for (const s of c.selections ?? []) {
    const o = s.odds ?? 1;
    if (!s.scored) product *= o;
    else if (s.settlement === 'WON') product *= o;
    else if (s.settlement === 'HALF_WON') product *= (o + 1) / 2;
    else if (s.settlement === 'HALF_LOST') product *= 0.5;
    else if (s.settlement === 'PUSH' || s.settlement === 'VOID') product *= 1;
    else if (s.settlement === 'LOST' || s.points <= 0) product = 0;
    else product *= o;
  }
  return Math.round(product * c.stakeAmount);
}

function isWon(c: Coupon) {
  return c.status === 'SCORED' && (c.won === true || (c.won == null && c.totalPoints > 0));
}

function isLost(c: Coupon) {
  return c.status === 'SCORED' && !isWon(c);
}

function SelectionLine({ sel, styles }: { sel: CouponSelection; styles: ReturnType<typeof createStyles> }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const raw = sel.selectionLabel ?? (sel.pick ? `${pickLabel(sel.pick)}` : t('matchDetail.selected'));
  // server labels look like "Match Winner: 1" — show the market once (localized) and the pick as a chip
  const pick = raw.split(': ').pop()!.replace(/\s*@\s*[\d.]+$/, '');
  const market = sel.marketName ? displayMarketName(sel.marketName) : null;
  const won = sel.scored && sel.points > 0;
  const lost = sel.scored && sel.points === 0 && sel.settlement !== 'VOID' && sel.settlement !== 'PUSH';
  const hasScore = sel.homeScore != null && sel.awayScore != null;
  const isLive = sel.matchStatus === 'LIVE';
  const halfTime =
    sel.htHomeScore != null && sel.htAwayScore != null && sel.matchStatus !== 'LIVE'
      ? t('predictions.scoreHalfTime', { score: `${sel.htHomeScore}-${sel.htAwayScore}` })
      : null;
  const statusLabel =
    sel.matchStatus === 'CANCELLED' || sel.matchStatus === 'ABANDONED'
      ? t('predictions.matchCancelled')
      : sel.matchStatus === 'POSTPONED'
        ? t('predictions.matchPostponed')
        : isLive && !hasScore
          ? t('common.live')
          : null;

  return (
    <View style={styles.selRow}>
      <View style={styles.selMain}>
        <View style={styles.selTeamsRow}>
          <Text style={[styles.selTeams, styles.selTeamsShrink, lost && styles.selectionLost]} numberOfLines={1}>
            {sel.homeTeam} – {sel.awayTeam}
          </Text>
          {hasScore && (
            <View style={[styles.scoreChip, isLive && styles.scoreChipLive]}>
              {isLive && <View style={styles.liveDot} />}
              <Text style={[styles.scoreText, isLive && styles.scoreTextLive]}>
                {sel.homeScore}-{sel.awayScore}
              </Text>
            </View>
          )}
          {statusLabel && <Text style={styles.matchStatusText}>{statusLabel}</Text>}
        </View>
        <View style={styles.selMeta}>
          {market && <Text style={styles.selMarket} numberOfLines={1}>{market}</Text>}
          <View style={styles.selChip}>
            <Text style={styles.selChipText} numberOfLines={1}>{pick}</Text>
          </View>
          {halfTime && <Text style={styles.halfTimeText} numberOfLines={1}>{halfTime}</Text>}
        </View>
      </View>
      {sel.odds != null && <Text style={styles.selOdds}>{sel.odds.toFixed(2)}</Text>}
      {sel.scored ? (
        <Ionicons
          name={won ? 'checkmark-circle' : lost ? 'close-circle' : 'remove-circle'}
          size={20}
          color={won ? colors.success : lost ? colors.danger : colors.textLight}
        />
      ) : (
        <Ionicons name="time-outline" size={18} color={colors.textLight} />
      )}
    </View>
  );
}

/** Also used for a friend's coupons (FriendCouponsScreen). */
export function CouponCard({ item, styles }: { item: Coupon; styles: ReturnType<typeof createStyles> }) {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const pending = isPending(item);
  const won = isWon(item);

  const context =
    item.context === 'GLOBAL'
      ? t('common.globalLeague')
      : item.context === 'PRIVATE_LEAGUE'
        ? t('common.privateLeague')
        : t('common.publicLeague');

  return (
    <View style={styles.card}>
      <View style={styles.cardHeader}>
        <View style={{ flex: 1 }}>
          <Text style={styles.cardTitle}>{context}</Text>
          <Text style={styles.cardLeague}>{item.leagueName}</Text>
          <Text style={styles.cardDate}>{formatDate(item.createdAt, dateLocale)}</Text>
        </View>
        {pending ? (
          <View style={[styles.statusBadge, styles.pendingBadge]}>
            <Text style={[styles.statusText, { color: colors.textMuted }]}>
              {item.scoredCount}/{item.selectionsCount}
            </Text>
          </View>
        ) : won ? (
          <View style={[styles.statusBadge, styles.wonBadge]}>
            <Text style={[styles.statusText, { color: colors.success }]}>{t('predictions.wonBadge')}</Text>
          </View>
        ) : (
          <View style={[styles.statusBadge, styles.lostBadge]}>
            <Text style={[styles.statusText, { color: colors.danger }]}>{t('predictions.lostBadge')}</Text>
          </View>
        )}
      </View>

      <View style={styles.metaRow}>
        <Text style={styles.metaChip}>
          {item.stakeAmount} {t('common.credits')}
        </Text>
        <Text style={styles.metaChip}>{t('predictions.matchesCount', { count: item.selectionsCount })}</Text>
        {won && (
          <Text style={[styles.metaChip, styles.pointsChip]}>
            {t('predictions.pointsGain', { points: item.totalPoints })}
          </Text>
        )}
        {pending && potentialPoints(item) > 0 && (
          <Text style={[styles.metaChip, styles.potentialChip]}>
            {t('predictions.pointsPotential', { points: potentialPoints(item) })}
          </Text>
        )}
      </View>

      {pending && item.scoredCount > 0 && (
        <Text style={styles.hint}>{t('predictions.allMustWin')}</Text>
      )}

      {item.selections?.length > 0 && (
        <View style={styles.selectionsBox}>
          {item.selections.map((sel) => (
            <SelectionLine key={sel.id} sel={sel} styles={styles} />
          ))}
        </View>
      )}
    </View>
  );
}

export function MyPredictionsScreen() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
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

  // Live match on a coupon: refresh every 15 s (the server updates live scores that often);
  // other open selections: every minute; nothing open: no polling. Only while this tab is focused.
  const pollMs = useMemo(() => {
    const open = coupons.flatMap((c) => c.selections).filter((s) => !s.scored);
    if (open.some((s) => s.matchStatus === 'LIVE')) return 15_000;
    return open.length > 0 ? 60_000 : 0;
  }, [coupons]);

  useFocusEffect(
    useCallback(() => {
      load();
    }, [load])
  );

  useFocusEffect(
    useCallback(() => {
      if (!pollMs) return undefined;
      const interval = setInterval(load, pollMs);
      return () => clearInterval(interval);
    }, [load, pollMs])
  );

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

  const tabs = useMemo(
    () =>
      [
        { key: 'pending' as const, label: t('predictions.pending') },
        { key: 'won' as const, label: t('predictions.won') },
        { key: 'lost' as const, label: t('predictions.lost') },
      ],
    [t]
  );

  const emptyMessages = useMemo(
    () =>
      ({
        pending: t('predictions.emptyPending'),
        won: t('predictions.emptyWon'),
        lost: t('predictions.emptyLost'),
      }) satisfies Record<TabKey, string>,
    [t]
  );

  if (loading) return <LoadingScreen />;

  return (
    <View style={styles.container}>
      <Text style={styles.subtitle}>{t('predictions.subtitle')}</Text>

      {demoStatus?.enabled && (
        <View style={styles.banner}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      <SegmentedControl
        options={tabs.map((tab) => ({
          key: tab.key,
          label: counts[tab.key] > 0 ? `${tab.label} (${counts[tab.key]})` : tab.label,
        }))}
        value={activeTab}
        onChange={setActiveTab}
      />

      <FlatList
        style={{ marginTop: spacing.md }}
        data={filtered}
        keyExtractor={(c) => String(c.id)}
        refreshControl={
          <RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); load(); }} tintColor={colors.primary} />
        }
        ListEmptyComponent={<EmptyState title={emptyMessages[activeTab]} />}
        contentContainerStyle={filtered.length === 0 ? styles.emptyList : styles.listContent}
        renderItem={({ item }) => <CouponCard item={item} styles={styles} />}
      />
    </View>
  );
}

export const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
  container: { flex: 1, padding: 16, backgroundColor: colors.background, width: '100%', maxWidth: 760, alignSelf: 'center' },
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
  lostBadge: { backgroundColor: colors.dangerSoft },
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
  potentialChip: { color: colors.primary, fontWeight: '800' },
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
  selRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, paddingVertical: 6 },
  selMain: { flex: 1, minWidth: 0 },
  selTeams: { fontSize: 14, fontWeight: '700', color: colors.text },
  selTeamsRow: { flexDirection: 'row', alignItems: 'center', gap: 6 },
  selTeamsShrink: { flexShrink: 1 },
  scoreChip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 7,
    paddingVertical: 1,
    borderRadius: radius.sm,
    backgroundColor: colors.pickDefault,
  },
  scoreChipLive: { backgroundColor: colors.dangerSoft },
  liveDot: { width: 6, height: 6, borderRadius: 3, backgroundColor: colors.danger },
  scoreText: { fontSize: 13, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
  scoreTextLive: { color: colors.danger },
  matchStatusText: { fontSize: 11, fontWeight: '700', color: colors.textMuted },
  halfTimeText: { fontSize: 11, color: colors.textLight, fontWeight: '600', flexShrink: 0 },
  selMeta: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 3 },
  selMarket: { fontSize: 12, color: colors.textMuted, fontWeight: '600', flexShrink: 1 },
  selChip: { backgroundColor: colors.selection, borderRadius: 6, paddingHorizontal: 6, paddingVertical: 1 },
  selChipText: { fontSize: 11, fontWeight: '800', color: colors.onSelection },
  selOdds: { fontSize: 15, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
  });
