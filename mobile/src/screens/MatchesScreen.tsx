import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Image,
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

type LeagueSection = {
  key: string;
  title: string;
  country?: string | null;
  logo?: string | null;
  order: number;
  firstKickoff: number;
  total: number;
  data: Match[];
};

function leagueKey(m: Match): string {
  return m.competitionId ?? m.competitionName ?? '__other';
}

const FAST_POLL_MS = 5_000;
/** With many leagues only the first ones (priority order) start expanded. */
const DEFAULT_EXPANDED_SECTIONS = 5;
const MAX_LEAGUE_CHIPS = 15;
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
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});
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

  const chipLeagues = useMemo(() => leagues.slice(0, MAX_LEAGUE_CHIPS), [leagues]);

  useEffect(() => {
    if (leagueFilter && !leagues.some(([name]) => name === leagueFilter)) {
      setLeagueFilter(null);
    }
  }, [leagues, leagueFilter]);

  const visibleMatches = useMemo(
    () => (leagueFilter ? matches.filter((m) => m.competitionName === leagueFilter) : matches),
    [matches, leagueFilter]
  );

  /**
   * One section per league: configured order first, then by earliest kickoff. Matches by kickoff.
   * If the backend sends no league info at all (older backend / provider without leagues),
   * group by day instead of showing everything under a single "Other" header.
   */
  const allSections = useMemo((): LeagueSection[] => {
    const byDay = visibleMatches.length > 0 && visibleMatches.every((m) => !m.competitionId && !m.competitionName);
    const groups = new Map<string, LeagueSection>();
    for (const match of visibleMatches) {
      const dayLabel = new Date(match.kickoffAt).toLocaleDateString(dateLocale, {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
      });
      const key = byDay ? `day:${dayLabel}` : leagueKey(match);
      const kickoff = new Date(match.kickoffAt).getTime();
      let section = groups.get(key);
      if (!section) {
        section = {
          key,
          title: byDay ? dayLabel : match.competitionName ?? t('matches.otherLeagues'),
          country: byDay ? null : match.competitionCountry,
          logo: byDay ? null : match.competitionLogo,
          order: byDay ? 0 : match.competitionOrder ?? Number.MAX_SAFE_INTEGER,
          firstKickoff: kickoff,
          total: 0,
          data: [],
        };
        groups.set(key, section);
      }
      section.data.push(match);
      section.total += 1;
      section.firstKickoff = Math.min(section.firstKickoff, kickoff);
    }
    const list = Array.from(groups.values());
    for (const section of list) {
      section.data.sort((a, b) => new Date(a.kickoffAt).getTime() - new Date(b.kickoffAt).getTime());
    }
    return list.sort(
      (a, b) => a.order - b.order || a.firstKickoff - b.firstKickoff || a.title.localeCompare(b.title)
    );
  }, [visibleMatches, t, dateLocale]);

  /** Explicit user choice wins; otherwise only the first sections are expanded (single league: always). */
  const isSectionCollapsed = useCallback(
    (key: string, index: number) =>
      collapsed[key] ?? (!leagueFilter && index >= DEFAULT_EXPANDED_SECTIONS),
    [collapsed, leagueFilter]
  );

  const sections = useMemo(
    () =>
      allSections.map((section, index) =>
        isSectionCollapsed(section.key, index) ? { ...section, data: [] } : section
      ),
    [allSections, isSectionCollapsed]
  );

  const collapsedKeys = useMemo(
    () => new Set(allSections.filter((sec, i) => isSectionCollapsed(sec.key, i)).map((sec) => sec.key)),
    [allSections, isSectionCollapsed]
  );

  const toggleSection = (key: string) =>
    setCollapsed((prev) => ({ ...prev, [key]: !collapsedKeys.has(key) }));

  const allCollapsed = allSections.length > 0 && collapsedKeys.size === allSections.length;
  const toggleAll = () =>
    setCollapsed(Object.fromEntries(allSections.map((sec) => [sec.key, !allCollapsed])));

  const formatKickoffLabel = (match: Match) =>
    new Date(match.kickoffAt).toLocaleString(dateLocale, {
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
    });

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
              <View>
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                contentContainerStyle={styles.chips}
              >
                {[[null, matches.length] as [string | null, number], ...chipLeagues].map(([name, count]) => {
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
              {!leagueFilter && allSections.length > 1 && (
                <TouchableOpacity onPress={toggleAll} style={styles.toggleAll} activeOpacity={0.7}>
                  <Text style={styles.toggleAllText}>
                    {allCollapsed ? t('matches.expandAll') : t('matches.collapseAll')}
                  </Text>
                </TouchableOpacity>
              )}
              </View>
            ) : null
          }
          ListEmptyComponent={<Text style={styles.empty}>{t('matches.noMatchesInLeague')}</Text>}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} />}
          sections={sections}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ paddingBottom: listPaddingBottom }}
          stickySectionHeadersEnabled
          renderSectionHeader={({ section }) => {
            const isCollapsed = collapsedKeys.has(section.key);
            return (
              <TouchableOpacity
                style={styles.sectionHeader}
                onPress={() => toggleSection(section.key)}
                activeOpacity={0.8}
              >
                {section.logo ? (
                  <Image source={{ uri: section.logo }} style={styles.leagueLogo} resizeMode="contain" />
                ) : (
                  <View style={[styles.leagueLogo, styles.leagueLogoFallback]}>
                    <Text style={styles.leagueLogoText}>{section.title.charAt(0)}</Text>
                  </View>
                )}
                <View style={styles.sectionTitleBox}>
                  <Text style={styles.sectionTitle} numberOfLines={1}>
                    {section.title}
                  </Text>
                  {!!section.country && (
                    <Text style={styles.sectionCountry} numberOfLines={1}>
                      {section.country}
                    </Text>
                  )}
                </View>
                <Text style={styles.sectionCount}>{t('matches.matchCount', { count: section.total })}</Text>
                <Text style={styles.chevron}>{isCollapsed ? '▸' : '▾'}</Text>
              </TouchableOpacity>
            );
          }}
          renderItem={({ item }) => (
            <CompactMatchRow
              match={item}
              selectedSelection={selections[item.id]}
              onSelectMl={(option) => handleSelectMl(item, option)}
              oddsPending={isOddsPending(item)}
              showCompetition={false}
              kickoffLabel={formatKickoffLabel(item)}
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
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
    },
    leagueLogo: { width: 24, height: 24, borderRadius: 4 },
    leagueLogoFallback: {
      backgroundColor: colors.primaryMuted,
      alignItems: 'center',
      justifyContent: 'center',
    },
    leagueLogoText: { fontSize: 12, fontWeight: '800', color: colors.primary },
    sectionTitleBox: { flex: 1 },
    sectionTitle: { fontSize: 14, fontWeight: '800', color: colors.text },
    sectionCountry: { fontSize: 11, fontWeight: '600', color: colors.textMuted },
    sectionCount: { fontSize: 11, fontWeight: '700', color: colors.textMuted },
    chevron: { fontSize: 14, color: colors.textMuted, width: 14, textAlign: 'center' },
    toggleAll: { alignSelf: 'flex-end', paddingHorizontal: spacing.md, paddingBottom: spacing.xs },
    toggleAllText: { fontSize: 12, fontWeight: '700', color: colors.primary },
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
