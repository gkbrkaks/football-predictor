import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  RefreshControl,
  ScrollView,
  SectionList,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { CompactMatchRow } from '../components/CompactMatchRow';
import { CouponBottomSheet } from '../components/CouponBottomSheet';
import { useCouponSubmit } from '../hooks/useCouponSubmit';
import { demoService, type DemoStatus } from '../services/demoService';
import { matchService } from '../services/matchService';
import { initCouponDraft, useCouponDraft } from '../stores/couponDraft';
import type { CouponContext, Match, OddsOption } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';
import { oddsOptionToSelection } from '../utils/couponSelection';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';

type Route = RouteProp<MatchesStackParamList & RootStackParamList, 'MatchesList' | 'CouponMatches'>;

type MatchSection = {
  title: string;
  data: Match[];
};

const FAST_POLL_MS = 5_000;
const SLOW_POLL_MS = 30_000;
/** Stop showing a spinner for a match whose odds did not arrive within this time. */
const ODDS_PENDING_MAX_MS = 90_000;

function hasMlOdds(match: Match): boolean {
  return !!(match.mlOdds?.home || match.mlOdds?.draw || match.mlOdds?.away);
}

function isBettable(match: Match): boolean {
  return match.status === 'SCHEDULED' && new Date(match.kickoffAt).getTime() > Date.now();
}

export function MatchesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<MatchesStackParamList>>();
  const route = useRoute<Route>();
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const params = route.params ?? {};
  const context: CouponContext = params.context ?? 'GLOBAL';
  const leagueId = params.leagueId;
  const leagueName = params.leagueName ?? t('common.globalLeague');

  const { selections, stake, setStake, upsertSelection, removeSelection, pendingCount } =
    useCouponDraft();
  const {
    credits,
    loadCredits,
    submitting,
    submit,
    stakeValid,
    totalOdds,
    potentialPoints,
    parsedStake,
  } = useCouponSubmit();

  const [matches, setMatches] = useState<Match[]>([]);
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [leagueFilter, setLeagueFilter] = useState<string | null>(null);
  /** When we first saw each match without odds (to time out the spinner). */
  const missingSince = useRef<Map<number, number>>(new Map());

  const canBet = !demoStatus?.enabled || demoStatus.phase === 'BETTING';

  useEffect(() => {
    initCouponDraft({ context, leagueId, leagueName });
  }, [context, leagueId, leagueName]);

  const refreshStatus = useCallback(async () => {
    const demoRes = await demoService.status();
    setDemoStatus(demoRes.data);
    return demoRes.data;
  }, []);

  const loadMatches = useCallback(async () => {
    const status = await refreshStatus();
    await loadCredits();
    if (status.enabled && status.phase !== 'BETTING') {
      setMatches([]);
      return;
    }
    const { data } = await matchService.list('SCHEDULED');
    const now = Date.now();
    for (const m of data) {
      if (hasMlOdds(m)) missingSince.current.delete(m.id);
      else if (!missingSince.current.has(m.id)) missingSince.current.set(m.id, now);
    }
    setMatches(data.filter((m) => m.status !== 'FINISHED'));
  }, [refreshStatus, loadCredits]);

  const isOddsPending = useCallback((m: Match) => {
    if (hasMlOdds(m) || !isBettable(m)) return false;
    const since = missingSince.current.get(m.id);
    return since == null || Date.now() - since < ODDS_PENDING_MAX_MS;
  }, []);

  // Poll fast while the server is still fetching odds for some rows, slowly otherwise.
  const anyPending = matches.some(isOddsPending);

  useEffect(() => {
    loadMatches().finally(() => setLoading(false));
  }, [loadMatches]);

  useEffect(() => {
    const interval = setInterval(loadMatches, anyPending ? FAST_POLL_MS : SLOW_POLL_MS);
    return () => clearInterval(interval);
  }, [loadMatches, anyPending]);

  const onRefresh = useCallback(async () => {
    setRefreshing(true);
    try {
      await loadMatches();
    } finally {
      setRefreshing(false);
    }
  }, [loadMatches]);

  /** Leagues present in the list, most matches first. */
  const leagues = useMemo(() => {
    const counts = new Map<string, number>();
    for (const m of matches) {
      if (m.competitionName) counts.set(m.competitionName, (counts.get(m.competitionName) ?? 0) + 1);
    }
    return Array.from(counts.entries()).sort((a, b) => b[1] - a[1]);
  }, [matches]);

  useEffect(() => {
    if (leagueFilter && !leagues.some(([name]) => name === leagueFilter)) {
      setLeagueFilter(null);
    }
  }, [leagues, leagueFilter]);

  const visibleMatches = useMemo(
    () => (leagueFilter ? matches.filter((m) => m.competitionName === leagueFilter) : matches),
    [matches, leagueFilter]
  );

  const sections = useMemo((): MatchSection[] => {
    const groups = new Map<string, Match[]>();
    for (const match of visibleMatches) {
      const day = new Date(match.kickoffAt).toLocaleDateString(dateLocale, {
        weekday: 'short',
        day: 'numeric',
        month: 'short',
      });
      const time = new Date(match.kickoffAt).toLocaleTimeString(dateLocale, {
        hour: '2-digit',
        minute: '2-digit',
      });
      const key = `${day} · ${time}`;
      const list = groups.get(key) ?? [];
      list.push(match);
      groups.set(key, list);
    }
    return Array.from(groups.entries()).map(([title, data]) => ({ title, data }));
  }, [visibleMatches, dateLocale]);

  const handleSelectMl = (match: Match, option: OddsOption) => {
    if (match.predictionLocked || match.submitted) return;
    upsertSelection(oddsOptionToSelection(match.id, match.homeTeam, match.awayTeam, option));
  };

  const handleConfirm = async () => {
    if (!canBet) {
      Alert.alert(t('common.waiting'), demoStatus?.message ?? t('matches.cannotPlay'));
      return;
    }
    const ok = await submit();
    if (ok) {
      await loadMatches();
    }
  };

  const listPaddingBottom = pendingCount > 0 ? 88 : spacing.lg;

  return (
    <View style={styles.container}>
      <View style={styles.header}>
        <Text style={styles.headerTitle}>{leagueName}</Text>
        {credits != null && (
          <Text style={styles.headerBalance}>
            {t('matches.balance')}: {credits.credits}
          </Text>
        )}
      </View>

      {demoStatus?.enabled && (
        <View style={[styles.banner, !canBet && styles.bannerWaiting]}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      {loading ? (
        <ActivityIndicator size="large" color={colors.primary} style={{ marginTop: 24 }} />
      ) : !canBet ? (
        <View style={styles.waitBox}>
          <Text style={styles.waitTitle}>{t('matches.couponClosed')}</Text>
          <Text style={styles.waitText}>{t('matches.couponClosedHint')}</Text>
        </View>
      ) : matches.length === 0 ? (
        <Text style={styles.empty}>{t('matches.noMatches')}</Text>
      ) : (
        <SectionList
          ListHeaderComponent={
            leagues.length > 1 ? (
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.chips}
              >
                {[[null, matches.length] as [string | null, number], ...leagues].map(([name, count]) => {
                  const active = leagueFilter === name;
                  return (
                    <TouchableOpacity
                      key={name ?? '__all'}
                      style={[styles.chip, active && styles.chipActive]}
                      onPress={() => setLeagueFilter(name)}
                      activeOpacity={0.8}
                    >
                      <Text style={[styles.chipText, active && styles.chipTextActive]} numberOfLines={1}>
                        {name ?? t('matches.allLeagues')} ({count})
                      </Text>
                    </TouchableOpacity>
                  );
                })}
              </ScrollView>
            ) : null
          }
          ListEmptyComponent={<Text style={styles.empty}>{t('matches.noMatchesInLeague')}</Text>}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} />}
          sections={sections}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ paddingBottom: listPaddingBottom }}
          stickySectionHeadersEnabled
          renderSectionHeader={({ section }) => (
            <View style={styles.sectionHeader}>
              <Text style={styles.sectionTitle}>{section.title}</Text>
            </View>
          )}
          renderItem={({ item }) => (
            <CompactMatchRow
              match={item}
              selectedSelection={selections[item.id]}
              onSelectMl={(option) => handleSelectMl(item, option)}
              oddsPending={isOddsPending(item)}
              onOpenDetail={() =>
                navigation.navigate('MatchDetail', { matchId: item.id, couponMode: true })
              }
            />
          )}
        />
      )}

      {canBet && pendingCount > 0 && (
        <CouponBottomSheet
          selections={Object.values(selections)}
          credits={credits}
          stake={stake}
          totalOdds={totalOdds}
          potentialPoints={potentialPoints}
          parsedStake={parsedStake}
          stakeValid={stakeValid}
          submitting={submitting}
          onStakeChange={setStake}
          onRemove={removeSelection}
          onConfirm={handleConfirm}
        />
      )}
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    header: {
      backgroundColor: colors.primary,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
    },
    headerTitle: { color: colors.textInverse, fontWeight: '800', fontSize: 16, flex: 1 },
    headerBalance: { color: 'rgba(255,255,255,0.85)', fontWeight: '600', fontSize: 12 },
    banner: {
      backgroundColor: colors.successBg,
      padding: spacing.sm,
      marginHorizontal: spacing.md,
      marginTop: spacing.sm,
      borderRadius: radius.md,
    },
    bannerWaiting: { backgroundColor: colors.warningBg },
    bannerText: { color: colors.primary, fontWeight: '600', textAlign: 'center', fontSize: 13 },
    sectionHeader: {
      backgroundColor: colors.background,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
    },
    sectionTitle: { fontSize: 12, fontWeight: '700', color: colors.textMuted },
    waitBox: {
      margin: spacing.lg,
      padding: spacing.lg,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
    },
    waitTitle: { fontSize: 18, fontWeight: '700', marginBottom: spacing.sm, color: colors.text },
    waitText: { color: colors.textSecondary, lineHeight: 22 },
    empty: { color: colors.textLight, marginTop: spacing.xxl, textAlign: 'center' },
    chips: { paddingHorizontal: spacing.md, paddingVertical: spacing.sm, gap: spacing.xs },
    chip: {
      paddingHorizontal: spacing.md,
      paddingVertical: 6,
      borderRadius: 999,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.card,
      maxWidth: 220,
    },
    chipActive: { backgroundColor: colors.primary, borderColor: colors.primary },
    chipText: { fontSize: 12, fontWeight: '600', color: colors.text },
    chipTextActive: { color: colors.textInverse },
  });
