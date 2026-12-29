import { useMemo, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { SegmentedControl } from './ui';
import { formatOdds } from '../utils/format';
import { marketTypeName } from '../utils/marketTypes';
import type { PublicStats, PublicStatsPeriod } from '../types';

type Period = 'last30' | 'allTime';

/** Coupon statistics shown on every player's profile (also your own): last 30 days and all time. */
export function PublicStatsCard({ stats, hint }: { stats: PublicStats; hint?: string }) {
  const { colors } = useTheme();
  const { t, dateLocale } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [period, setPeriod] = useState<Period>('last30');
  const p: PublicStatsPeriod = period === 'last30' ? stats.last30Days : stats.allTime;

  const pct = (v: number | null | undefined) => {
    if (v == null) return '—';
    try {
      return new Intl.NumberFormat(dateLocale, { style: 'percent', maximumFractionDigits: 1 }).format(v / 100);
    } catch {
      return `%${v}`;
    }
  };
  const best = period === 'last30' ? marketTypeName(p.bestMarketType) : null;

  return (
    <View style={styles.card}>
      <View style={styles.head}>
        <Ionicons name="stats-chart" size={18} color={colors.gold} />
        <Text style={styles.title}>{t('publicStats.title')}</Text>
      </View>
      <SegmentedControl<Period>
        options={[
          { key: 'last30', label: t('publicStats.last30') },
          { key: 'allTime', label: t('publicStats.allTime') },
        ]}
        value={period}
        onChange={setPeriod}
      />
      <View style={styles.grid}>
        <Box label={t('publicStats.coupons')} value={String(p.coupons)} styles={styles} />
        <Box label={t('publicStats.won')} value={String(p.won)} styles={styles} />
        <Box label={t('publicStats.winRate')} value={pct(p.couponWinRate)} styles={styles} accent />
        <Box label={t('publicStats.accuracy')} value={pct(p.pickAccuracy)} styles={styles} accent />
        <Box label={t('publicStats.bestOdds')} value={p.bestWonOdds != null ? formatOdds(p.bestWonOdds) : '—'} styles={styles} />
        {period === 'last30' && (
          <Box
            label={t('publicStats.bestMarket')}
            value={best ? `${best}` : '—'}
            sub={best && p.bestMarketAccuracy != null ? pct(p.bestMarketAccuracy) : undefined}
            styles={styles}
            small
          />
        )}
      </View>
      {p.won + p.lost === 0 && <Text style={styles.hint}>{t('publicStats.empty')}</Text>}
      {hint ? <Text style={styles.hint}>{hint}</Text> : null}
    </View>
  );
}

function Box({ label, value, sub, styles, accent, small }: {
  label: string; value: string; sub?: string; styles: ReturnType<typeof createStyles>; accent?: boolean; small?: boolean;
}) {
  return (
    <View style={styles.box}>
      <Text style={[styles.value, accent && styles.valueAccent, small && styles.valueSmall]} numberOfLines={2}>{value}</Text>
      {sub ? <Text style={styles.sub}>{sub}</Text> : null}
      <Text style={styles.label} numberOfLines={2}>{label}</Text>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      width: '100%', backgroundColor: colors.card, borderRadius: radius.lg, padding: spacing.lg,
      borderWidth: 1, borderColor: colors.borderLight, marginTop: spacing.md, gap: spacing.md,
    },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    title: { flex: 1, fontSize: 17, fontWeight: '700', color: colors.text },
    grid: { flexDirection: 'row', flexWrap: 'wrap', marginHorizontal: -4 },
    box: { width: '33.33%', paddingHorizontal: 4, paddingVertical: spacing.sm, alignItems: 'center' },
    value: { fontSize: 20, fontWeight: '800', color: colors.text },
    valueAccent: { color: colors.primaryLight },
    valueSmall: { fontSize: 14, textAlign: 'center' },
    sub: { fontSize: 12, fontWeight: '700', color: colors.primaryLight },
    label: { fontSize: 11.5, color: colors.textSecondary, marginTop: 2, textAlign: 'center' },
    hint: { fontSize: 12, color: colors.textSecondary, lineHeight: 17 },
  });
}
