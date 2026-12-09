import { useCallback, useEffect, useMemo, useState } from 'react';
import { RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { translate, useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { EmptyState, LoadingScreen } from '../components/ui';
import { profileService } from '../services/profileService';
import { extractError } from '../utils/errors';
import { displayMarketName } from '../utils/oddsLayout';
import type { MarketStats, MarketStatsRow } from '../types';

/** Names for bet types that group several provider markets (e.g. "Goal Line" is an over/under too). */
const TYPE_KEYS: Record<string, string> = {
  MATCH_WINNER: 'matchWinner',
  OVER_UNDER: 'overUnder',
  FIRST_HALF_OVER_UNDER: 'firstHalfOverUnder',
  BOTH_TEAMS_SCORE: 'btts',
  CORRECT_SCORE: 'correctScore',
  ASIAN_HANDICAP: 'handicap',
  TOTAL_GOALS: 'exactGoals',
};

function rowName(row: MarketStatsRow): string {
  if (row.marketType && TYPE_KEYS[row.marketType]) return translate(`markets.names.${TYPE_KEYS[row.marketType]}`);
  return row.marketName ? displayMarketName(row.marketName) : '—';
}

function formatPercent(value: number, locale: string): string {
  try {
    return new Intl.NumberFormat(locale, { style: 'percent', maximumFractionDigits: 1 }).format(value / 100);
  } catch {
    return `${Number.isInteger(value) ? value : value.toFixed(1)}%`;
  }
}

/** Premium: the user's own hit rate per bet type over the last 30 days of coupons. */
export function MyStatsScreen() {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [stats, setStats] = useState<MarketStats | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async () => {
    try {
      const { data } = await profileService.getMarketStats();
      setStats(data);
      setError(null);
    } catch (e) {
      setError(extractError(e));
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) return <LoadingScreen />;

  const tone = (accuracy: number | null) =>
    accuracy == null ? colors.textMuted : accuracy >= 60 ? colors.success : accuracy >= 40 ? colors.gold : colors.danger;

  // best bet type: highest hit rate among types with at least 3 settled picks
  const best = stats?.markets
    .filter((m) => m.accuracy != null && m.played >= 3)
    .sort((a, b) => (b.accuracy ?? 0) - (a.accuracy ?? 0) || b.played - a.played)[0];

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={
        <RefreshControl
          refreshing={refreshing}
          onRefresh={() => {
            setRefreshing(true);
            load();
          }}
          tintColor={colors.primary}
        />
      }
    >
      {error || !stats ? (
        <EmptyState title={error ?? t('common.error')} />
      ) : stats.markets.length === 0 ? (
        <EmptyState title={t('myStats.empty')} subtitle={t('myStats.emptyHint')} />
      ) : (
        <>
          <View style={styles.hero}>
            <View style={styles.heroTop}>
              <Text style={styles.heroLabel}>{t('myStats.overall')}</Text>
              <View style={styles.periodPill}>
                <Ionicons name="calendar-outline" size={12} color={colors.onHero} />
                <Text style={styles.periodText}>{t('myStats.period', { days: stats.days })}</Text>
              </View>
            </View>
            <Text style={styles.heroValue}>
              {stats.total.accuracy != null ? formatPercent(stats.total.accuracy, dateLocale) : '—'}
            </Text>
            <Text style={styles.heroSub}>
              {stats.total.played > 0
                ? t('myStats.summary', { played: stats.total.played, won: stats.total.won })
                : t('myStats.noResult')}
            </Text>
            <Bar value={stats.total.accuracy} color={colors.gold} track="rgba(255,255,255,0.18)" styles={styles} />
            {(stats.total.pending > 0 || stats.total.refunded > 0) && (
              <Text style={styles.heroMeta}>
                {[
                  stats.total.pending > 0 ? t('myStats.pending', { count: stats.total.pending }) : null,
                  stats.total.refunded > 0 ? t('myStats.refunded', { count: stats.total.refunded }) : null,
                ]
                  .filter(Boolean)
                  .join(' · ')}
              </Text>
            )}
          </View>

          {best && (
            <View style={styles.bestCard}>
              <Ionicons name="trophy" size={18} color={colors.gold} />
              <View style={{ flex: 1 }}>
                <Text style={styles.bestLabel}>{t('myStats.best')}</Text>
                <Text style={styles.bestName}>{rowName(best)}</Text>
              </View>
              <Text style={[styles.bestValue, { color: tone(best.accuracy) }]}>{formatPercent(best.accuracy!, dateLocale)}</Text>
            </View>
          )}

          {stats.markets.map((row) => (
            <View key={row.marketType ?? row.marketName} style={styles.row}>
              <View style={styles.rowHead}>
                <Text style={styles.rowName} numberOfLines={2}>
                  {rowName(row)}
                </Text>
                <Text style={[styles.rowValue, { color: tone(row.accuracy) }]}>
                  {row.accuracy != null ? formatPercent(row.accuracy, dateLocale) : '—'}
                </Text>
              </View>
              <Bar value={row.accuracy} color={tone(row.accuracy)} track={colors.border} styles={styles} />
              <View style={styles.rowFoot}>
                <Text style={styles.rowMeta}>
                  {row.played > 0 ? t('myStats.row', { played: row.played, won: row.won }) : t('myStats.noResult')}
                </Text>
                {(row.pending > 0 || row.refunded > 0) && (
                  <Text style={styles.rowExtra}>
                    {[
                      row.pending > 0 ? t('myStats.pending', { count: row.pending }) : null,
                      row.refunded > 0 ? t('myStats.refunded', { count: row.refunded }) : null,
                    ]
                      .filter(Boolean)
                      .join(' · ')}
                  </Text>
                )}
              </View>
            </View>
          ))}

          <Text style={styles.note}>{t('myStats.note')}</Text>
        </>
      )}
    </ScrollView>
  );
}

function Bar({
  value,
  color,
  track,
  styles,
}: {
  value: number | null;
  color: string;
  track: string;
  styles: ReturnType<typeof createStyles>;
}) {
  return (
    <View style={[styles.bar, { backgroundColor: track }]}>
      <View style={[styles.barFill, { width: `${Math.max(0, Math.min(100, value ?? 0))}%`, backgroundColor: color }]} />
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, paddingBottom: spacing.xxxl, gap: spacing.md },
    hero: { backgroundColor: colors.hero, borderRadius: radius.xl, padding: spacing.lg, gap: 6 },
    heroTop: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    heroLabel: { color: colors.onHeroMuted, fontSize: 13, fontWeight: '700' },
    periodPill: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      backgroundColor: 'rgba(255,255,255,0.14)',
      borderRadius: 999,
      paddingHorizontal: 10,
      paddingVertical: 4,
    },
    periodText: { color: colors.onHero, fontSize: 11, fontWeight: '700' },
    heroValue: { color: colors.onHero, fontSize: 44, fontWeight: '900', letterSpacing: -1 },
    heroSub: { color: colors.onHero, fontSize: 14, fontWeight: '600', marginBottom: 4 },
    heroMeta: { color: colors.onHeroMuted, fontSize: 12, marginTop: 4 },
    bestCard: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.gold,
      padding: spacing.md,
    },
    bestLabel: { color: colors.textSecondary, fontSize: 12, fontWeight: '600' },
    bestName: { color: colors.text, fontSize: 15, fontWeight: '800', marginTop: 2 },
    bestValue: { fontSize: 20, fontWeight: '900' },
    row: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.border,
      padding: spacing.md,
      gap: spacing.sm,
    },
    rowHead: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    rowName: { flex: 1, color: colors.text, fontSize: 15, fontWeight: '800' },
    rowValue: { fontSize: 18, fontWeight: '900' },
    rowFoot: { flexDirection: 'row', justifyContent: 'space-between', gap: spacing.sm, flexWrap: 'wrap' },
    rowMeta: { color: colors.textSecondary, fontSize: 12, fontWeight: '600' },
    rowExtra: { color: colors.textMuted, fontSize: 12 },
    bar: { height: 8, borderRadius: 4, overflow: 'hidden' },
    barFill: { height: '100%', borderRadius: 4 },
    note: { color: colors.textMuted, fontSize: 12, lineHeight: 17, marginTop: spacing.sm },
  });
}
