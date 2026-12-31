import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FlatList,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useBottomTabBarHeight } from '@react-navigation/bottom-tabs';
import { useTranslation } from '../i18n';
import { useTheme } from '../theme';
import { authService } from '../services/authService';
import { leaderboardService } from '../services/leaderboardService';
import { leagueService } from '../services/leagueService';
import type { LeaderboardEntry, LeaderboardMe, League, PeriodType } from '../types';
import { EmptyState, LoadingScreen, SegmentedControl } from '../components/ui';
import Ionicons from '@expo/vector-icons/Ionicons';
import { radius, spacing } from '../theme';
import { PremiumBadge } from '../components/PremiumBadge';
import { relationIcon, usePlayerTap } from '../hooks/usePlayerTap';

function leagueLabel(
  league: League,
  t: (key: string, params?: Record<string, string | number>) => string,
) {
  if (league.leagueType === 'GLOBAL') return t('common.global');
  if (league.leagueType === 'PRIVATE') return t('leaderboard.privateLeague', { name: league.name });
  return league.name;
}

export function LeaderboardScreen() {
  const { t, locale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const tabBarHeight = useBottomTabBarHeight();

  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
  const [myRank, setMyRank] = useState<LeaderboardMe | null>(null);
  const [leagues, setLeagues] = useState<League[]>([]);
  const [selectedLeagueId, setSelectedLeagueId] = useState<number | undefined>(undefined);
  const [period, setPeriod] = useState<PeriodType>('ALL_TIME');
  const [myUserId, setMyUserId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);

  const PERIODS = useMemo(
    () => [
      { key: 'WEEKLY' as PeriodType, label: t('leaderboard.weekly') },
      { key: 'MONTHLY' as PeriodType, label: t('leaderboard.monthly') },
      { key: 'ALL_TIME' as PeriodType, label: t('leaderboard.allTime') },
    ],
    [t, locale],
  );

  const load = useCallback(async () => {
    const params = { leagueId: selectedLeagueId, period };
    const [listRes, meRes, leaguesRes, userRes] = await Promise.all([
      leaderboardService.list(params),
      leaderboardService.me(params).catch(() => null),
      leagueService.list().catch(() => ({ data: [] as League[] })),
      authService.me().catch(() => null),
    ]);
    setEntries(listRes.data);
    setMyRank(meRes?.data ?? null);
    setLeagues(leaguesRes.data);
    setMyUserId(userRes?.data.id ?? null);
    setLoading(false);
  }, [selectedLeagueId, period]);
  const onPlayerTap = usePlayerTap(load);

  useEffect(() => {
    load();
    const interval = setInterval(load, 10000);
    return () => clearInterval(interval);
  }, [load]);

  const globalLeague = leagues.find((l) => l.leagueType === 'GLOBAL');
  const activeLeagueId = selectedLeagueId ?? globalLeague?.id;

  return (
    <View style={styles.container}>
      <View style={styles.periodSection}>
        <SegmentedControl options={PERIODS} value={period} onChange={setPeriod} />
      </View>

      {leagues.length > 0 && (
        <>
          <Text style={styles.filterLabel}>{t('leaderboard.selectLeague')}</Text>
          <View style={styles.leagueRow}>
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.leagueScrollContent}
            >
            {leagues.map((item) => {
              const active = activeLeagueId === item.id;
              return (
                <TouchableOpacity
                  key={item.id}
                  style={[styles.leagueChip, active && styles.leagueChipActive]}
                  onPress={() => setSelectedLeagueId(item.id === globalLeague?.id ? undefined : item.id)}
                >
                  <Ionicons
                    name={item.leagueType === 'GLOBAL' ? 'earth' : item.leagueType === 'PRIVATE' ? 'lock-closed' : 'people'}
                    size={14}
                    color={active ? colors.primary : colors.textSecondary}
                  />
                  <Text
                    style={[styles.leagueChipText, active && styles.leagueChipTextActive]}
                    numberOfLines={1}
                  >
                    {leagueLabel(item, t)}
                  </Text>
                </TouchableOpacity>
              );
            })}
            </ScrollView>
          </View>
        </>
      )}

      {myRank && (
        <View style={styles.myRankBox}>
          <Text style={styles.myRankLabel}>{t('leaderboard.yourRank')}</Text>
          <Text style={styles.myRankValue}>
            {t('leaderboard.rankPoints', {
              rank: myRank.rank != null ? `#${myRank.rank}` : t('common.noRank'),
              points: myRank.totalPoints,
            })}
          </Text>
        </View>
      )}

      {loading ? (
        <LoadingScreen />
      ) : (
        <FlatList
          data={entries}
          keyExtractor={(e) => `${e.userId}-${e.rank}`}
          refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
          ListEmptyComponent={<EmptyState title={t('leaderboard.empty')} />}
          ListFooterComponent={
            entries.length >= 100 ? <Text style={styles.topNote}>{t('leaderboard.topNote')}</Text> : undefined
          }
          contentContainerStyle={{ paddingBottom: tabBarHeight + spacing.lg }}
          renderItem={({ item }) => {
            const isMe = item.userId === myUserId;
            const isTop = item.rank <= 3;
            const icon = relationIcon(item.relation);
            return (
              <TouchableOpacity
                style={[styles.row, isMe && styles.rowMe]}
                onPress={() => onPlayerTap(item)}
                disabled={!icon}
                activeOpacity={0.75}
              >
                <View style={[styles.rankCircle, isTop && styles.rankTopCircle]}>
                  <Text style={[styles.rank, isTop && styles.rankTop]}>{item.rank}</Text>
                </View>
                <View style={styles.nameWrap}>
                  <Text style={[styles.name, isMe && styles.nameMe]} numberOfLines={1}>
                    {item.username}{isMe ? ` · ${t('common.you')}` : ''}
                  </Text>
                  {item.premium && <PremiumBadge size={12} />}
                </View>
                <Text style={styles.points}>{item.totalPoints}</Text>
                {icon && <Ionicons name={icon} size={17} color={colors.textLight} style={{ marginLeft: 8 }} />}
              </TouchableOpacity>
            );
          }}
        />
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    topNote: { textAlign: 'center', color: colors.textSecondary, fontSize: 12.5, paddingVertical: spacing.lg },
    container: { flex: 1, padding: spacing.lg, backgroundColor: colors.background, width: '100%', maxWidth: 760, alignSelf: 'center' },
    periodSection: { marginBottom: spacing.sm },
    filterLabel: {
      fontSize: 12,
      fontWeight: '700',
      color: colors.textLight,
      textTransform: 'uppercase',
      letterSpacing: 0.6,
      marginTop: spacing.sm,
      marginBottom: spacing.sm,
    },
    leagueRow: {
      minHeight: 44,
      marginBottom: spacing.md,
      marginHorizontal: -spacing.lg,
    },
    leagueScrollContent: {
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.xs,
      paddingRight: spacing.xxl,
      gap: spacing.sm,
      flexDirection: 'row',
      alignItems: 'center',
    },
    leagueChip: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 6,
      paddingHorizontal: 14,
      paddingVertical: 10,
      borderRadius: radius.full,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.border,
      maxWidth: 180,
      minHeight: 38,
    },
    leagueChipActive: { backgroundColor: colors.primaryMuted, borderColor: colors.primary },
    leagueChipText: { fontSize: 13, fontWeight: '600', color: colors.textSecondary, flexShrink: 1 },
    leagueChipTextActive: { color: colors.primary },
    myRankBox: {
      backgroundColor: colors.primary,
      borderRadius: radius.lg,
      padding: spacing.lg,
      marginBottom: spacing.md,
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'center',
    },
    myRankLabel: { color: 'rgba(255,255,255,0.8)', fontSize: 14 },
    myRankValue: { color: colors.textInverse, fontWeight: '700', fontSize: 16 },
    row: {
      flexDirection: 'row',
      padding: spacing.md,
      marginBottom: spacing.sm,
      backgroundColor: colors.card,
      borderRadius: radius.md,
      borderWidth: 1,
      borderColor: colors.borderLight,
      alignItems: 'center',
      gap: spacing.md,
    },
    rowMe: { borderColor: colors.primary, backgroundColor: colors.primaryMuted },
    rankCircle: {
      width: 32,
      height: 32,
      borderRadius: 16,
      backgroundColor: colors.background,
      alignItems: 'center',
      justifyContent: 'center',
    },
    rankTopCircle: { backgroundColor: colors.accentSoft },
    rank: { fontWeight: '700', color: colors.textSecondary, fontSize: 13 },
    rankTop: { color: colors.accent },
    nameWrap: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 6 },
    name: { flexShrink: 1, fontWeight: '500', color: colors.text },
    nameMe: { fontWeight: '700', color: colors.primary },
    points: { fontWeight: '700', color: colors.text },
  });
}
