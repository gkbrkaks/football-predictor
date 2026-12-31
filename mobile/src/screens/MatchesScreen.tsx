import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Animated,
  RefreshControl,
  ScrollView,
  SectionList,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useFocusEffect, useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { CompactMatchRow } from '../components/CompactMatchRow';
import { CouponBottomSheet } from '../components/CouponBottomSheet';
import { useFloatingBottomInset } from '../hooks/useFloatingBottomInset';
import { PlayAreaPicker } from '../components/PlayAreaPicker';
import { storage } from '../utils/storage';
import { leagueService } from '../services/leagueService';
import { leagueDisplayName } from '../utils/leagueName';
import { useCouponSubmit } from '../hooks/useCouponSubmit';
import { useGuest } from '../auth/GuestContext';
import { demoService, type DemoStatus } from '../services/demoService';
import { matchService } from '../services/matchService';
import { clearCouponSelections, initCouponDraft, useCouponDraft } from '../stores/couponDraft';
import type { CouponContext, League, Match, OddsOption } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';
import { oddsOptionToSelection } from '../utils/couponSelection';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { useResponsive } from '../hooks/useResponsive';
import { TeamAvatar } from '../components/ui';
import Ionicons from '@expo/vector-icons/Ionicons';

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

/** The Matches tab remembers which league it plays in (null = global). */
const PLAY_AREA_KEY = 'matchesPlayAreaLeagueId';
/** Set once the user has seen (closed) the play-area hint or opened the picker. */
const PLAY_AREA_HINT_KEY = 'matchesPlayAreaHintSeen';

function couponContextOf(league: League): CouponContext {
  return league.leagueType === 'PRIVATE' ? 'PRIVATE_LEAGUE' : league.leagueType === 'PUBLIC' ? 'PUBLIC_LEAGUE' : 'GLOBAL';
}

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
  // The Matches tab itself (no league given by the route) lets the user pick the play area;
  // a league's "Kupon Yap" screen stays fixed to that league.
  const { isGuest, requireAccount } = useGuest();
  const canPickArea = route.name === 'MatchesList' && !params.context && !isGuest;
  const [myLeagues, setMyLeagues] = useState<League[]>([]);
  const [pickedLeagueId, setPickedLeagueId] = useState<number | null>(null);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [storedAreaRead, setStoredAreaRead] = useState(!canPickArea);
  const [leaguesLoaded, setLeaguesLoaded] = useState(false);
  /** Until the remembered league is known, show no balance rather than the global one for a moment. */
  const areaResolved = storedAreaRead && (pickedLeagueId == null || leaguesLoaded);
  const pickedLeague = canPickArea && pickedLeagueId != null
    ? myLeagues.find((l) => l.id === pickedLeagueId && l.leagueType !== 'GLOBAL' && !l.readOnly)
    : undefined;
  const context: CouponContext = pickedLeague ? couponContextOf(pickedLeague) : params.context ?? 'GLOBAL';
  const leagueId = pickedLeague ? pickedLeague.id : params.leagueId;
  const leagueName = pickedLeague
    ? leagueDisplayName(pickedLeague.name, pickedLeague.leagueType, t)
    : params.leagueName ?? t('common.globalLeague');
  const pickableLeagues = myLeagues.filter((l) => l.leagueType === 'GLOBAL' || l.myRole != null);
  const showPicker = canPickArea && pickableLeagues.some((l) => l.leagueType !== 'GLOBAL');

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
  } = useCouponSubmit({ context, leagueId });

  const { width, columns, contentMaxWidth, gutter } = useResponsive();
  const [matches, setMatches] = useState<Match[]>([]);
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [leagueFilter, setLeagueFilter] = useState<string | null>(null);
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});
  /** When we first saw each match without odds (to time out the spinner). */
  const missingSince = useRef<Map<number, number>>(new Map());

  const canBet = !demoStatus?.enabled || demoStatus.phase === 'BETTING';

  // The focused coupon screen owns the shared draft: coming back to this screen (e.g. the Matches
  // tab after a league's coupon screen) points the draft at this screen's play area again.
  useFocusEffect(
    useCallback(() => {
      initCouponDraft({ context, leagueId, leagueName });
      loadCredits().catch(() => undefined);
    }, [context, leagueId, leagueName, loadCredits])
  );

  // remembered play area of the Matches tab
  useEffect(() => {
    if (!canPickArea) return;
    storage.getItem(PLAY_AREA_KEY)
      .then((v) => {
        const id = v ? Number(v) : NaN;
        if (Number.isFinite(id)) setPickedLeagueId((cur) => cur ?? id);
      })
      .catch(() => undefined)
      .finally(() => setStoredAreaRead(true));
  }, [canPickArea]);

  // the user's leagues (joined/left/locked ones change while the app runs): reload on focus
  useFocusEffect(
    useCallback(() => {
      if (!canPickArea) return;
      leagueService
        .list()
        .then((res) => setMyLeagues(res.data))
        .catch(() => undefined)
        .finally(() => setLeaguesLoaded(true));
    }, [canPickArea])
  );

  // one-time hint under the play-area card, for users who can switch between leagues
  const [hintVisible, setHintVisible] = useState(false);
  useEffect(() => {
    if (!showPicker) return;
    let cancelled = false;
    storage.getItem(PLAY_AREA_HINT_KEY)
      .then((v) => { if (!cancelled && !v) setHintVisible(true); })
      .catch(() => undefined);
    return () => { cancelled = true; };
  }, [showPicker]);
  const dismissHint = useCallback(() => {
    setHintVisible(false);
    storage.setItem(PLAY_AREA_HINT_KEY, '1').catch(() => undefined);
  }, []);
  const openPicker = useCallback(() => {
    if (hintVisible) dismissHint();
    setPickerOpen(true);
  }, [hintVisible, dismissHint]);

  // short confirmation after switching the play area
  const [toast, setToast] = useState<string | null>(null);
  const toastOpacity = useRef(new Animated.Value(0)).current;
  const toastTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const showToast = useCallback((text: string) => {
    if (toastTimer.current) clearTimeout(toastTimer.current);
    setToast(text);
    Animated.timing(toastOpacity, { toValue: 1, duration: 180, useNativeDriver: true }).start();
    toastTimer.current = setTimeout(() => {
      Animated.timing(toastOpacity, { toValue: 0, duration: 220, useNativeDriver: true }).start(() => setToast(null));
    }, 2200);
  }, [toastOpacity]);
  useEffect(() => () => { if (toastTimer.current) clearTimeout(toastTimer.current); }, []);

  const pickArea = useCallback((league: League, balance?: number) => {
    const name = leagueDisplayName(league.name, league.leagueType, t);
    showToast(balance != null
      ? t('matches.playAreaChangedCredits', { name, credits: balance })
      : t('matches.playAreaChanged', { name }));
    setPickerOpen(false);
    const id = league.leagueType === 'GLOBAL' ? null : league.id;
    setPickedLeagueId(id);
    (id == null ? storage.deleteItem(PLAY_AREA_KEY) : storage.setItem(PLAY_AREA_KEY, String(id))).catch(
      () => undefined
    );
  }, [showToast, t]);

  const openPremium = useCallback(() => {
    setPickerOpen(false);
    (navigation as unknown as NativeStackNavigationProp<RootStackParamList>).navigate('Premium');
  }, [navigation]);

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

  const handleSelectMl = (match: Match, option: OddsOption) => {
    if (match.predictionLocked || match.submitted) return;
    // tapping the picked odds again takes the match out of the coupon
    if (selections[match.id]?.selectionKey === option.key) {
      removeSelection(match.id);
      return;
    }
    upsertSelection(oddsOptionToSelection(match.id, match.homeTeam, match.awayTeam, option));
    // a guest's first pick: the sign-up sheet (the pick stays on the coupon)
    if (isGuest) requireAccount('pick', { once: true });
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

  const bottomInset = useFloatingBottomInset();
  const listPaddingBottom = (pendingCount > 0 ? 110 : spacing.xxl) + bottomInset;
  // center the list on wide screens and keep a comfortable gutter on phones
  const sidePadding = Math.max(gutter, (width - contentMaxWidth) / 2 + gutter);

  /** Each list row is one line of the card grid (1 card on phones, 2-3 on tablets / web). */
  const gridSections = useMemo(
    () =>
      sections.map((section) => {
        const rows: Match[][] = [];
        for (let i = 0; i < section.data.length; i += columns) rows.push(section.data.slice(i, i + columns));
        return { ...section, data: rows };
      }),
    [sections, columns]
  );

  const listHeader = (
    <View style={styles.headerBlock}>
      <TouchableOpacity
        style={styles.contextCard}
        disabled={!showPicker}
        onPress={openPicker}
        activeOpacity={0.85}
        accessibilityRole={showPicker ? 'button' : undefined}
        accessibilityLabel={showPicker ? t('matches.changePlayArea') : undefined}
      >
        <View style={styles.contextRow}>
          <View style={styles.contextLeft}>
            <View style={styles.contextIcon}>
              <Ionicons name="trophy" size={16} color={colors.onHero} />
            </View>
            <View style={styles.contextText}>
              <Text style={styles.contextLabel}>{t('matches.playingIn')}</Text>
              <Text style={styles.contextTitle} numberOfLines={1}>{leagueName}</Text>
            </View>
          </View>
          {showPicker ? (
            <View style={styles.changeBtn}>
              <Ionicons name="swap-horizontal" size={16} color={colors.onHero} />
              <Text style={styles.changeText}>{t('matches.change')}</Text>
            </View>
          ) : (
            credits != null && areaResolved && (
              <View style={styles.balancePill}>
                <Ionicons name="wallet-outline" size={15} color={colors.primary} />
                <Text style={styles.balanceText}>{credits.credits}</Text>
                <Text style={styles.balanceUnit}>{t('common.credits')}</Text>
              </View>
            )
          )}
        </View>
        {showPicker && (
          <View style={styles.contextFooter}>
            <View style={styles.footerItem}>
              <Ionicons name="wallet-outline" size={15} color={colors.onHeroMuted} />
              <Text style={styles.footerStrong}>{credits != null && areaResolved ? credits.credits : '—'}</Text>
              <Text style={styles.footerMuted}>{t('common.credits')}</Text>
            </View>
            <View style={styles.footerItem}>
              <Text style={styles.footerMuted}>{t('matches.playAreaCount', { count: pickableLeagues.length })}</Text>
              <Ionicons name="chevron-forward" size={14} color={colors.onHeroMuted} />
            </View>
          </View>
        )}
      </TouchableOpacity>

      {showPicker && hintVisible && (
        <View style={styles.hint}>
          <View style={styles.hintArrow} />
          <Ionicons name="bulb-outline" size={18} color={colors.primary} />
          <Text style={styles.hintText}>{t('matches.playAreaHint')}</Text>
          <TouchableOpacity onPress={dismissHint} hitSlop={10} accessibilityLabel={t('matches.closePicker')}>
            <Ionicons name="close" size={18} color={colors.textMuted} />
          </TouchableOpacity>
        </View>
      )}

      {leagues.length > 1 && (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips}>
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
                  {name ?? t('matches.allLeagues')}
                </Text>
                <View style={[styles.chipCount, active && styles.chipCountActive]}>
                  <Text style={[styles.chipCountText, active && styles.chipTextActive]}>{count}</Text>
                </View>
              </TouchableOpacity>
            );
          })}
        </ScrollView>
      )}

      {!leagueFilter && allSections.length > 1 && (
        <TouchableOpacity onPress={toggleAll} style={styles.toggleAll} activeOpacity={0.7}>
          <Ionicons name={allCollapsed ? 'chevron-expand' : 'chevron-collapse'} size={14} color={colors.primary} />
          <Text style={styles.toggleAllText}>
            {allCollapsed ? t('matches.expandAll') : t('matches.collapseAll')}
          </Text>
        </TouchableOpacity>
      )}
    </View>
  );

  return (
    <View style={styles.container}>
      {toast != null && (
        <Animated.View pointerEvents="none" style={[styles.toast, { bottom: bottomInset + (pendingCount > 0 ? 110 : spacing.md), opacity: toastOpacity }]}>
          <Ionicons name="checkmark-circle" size={18} color={colors.onHero} />
          <Text style={styles.toastText} numberOfLines={2}>{toast}</Text>
        </Animated.View>
      )}
      {demoStatus?.enabled && (
        <View style={[styles.banner, !canBet && styles.bannerWaiting]}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      {loading ? (
        <ActivityIndicator size="large" color={colors.primary} style={{ marginTop: 48 }} />
      ) : !canBet ? (
        <View style={styles.waitBox}>
          <Text style={styles.waitTitle}>{t('matches.couponClosed')}</Text>
          <Text style={styles.waitText}>{t('matches.couponClosedHint')}</Text>
        </View>
      ) : matches.length === 0 ? (
        <View style={styles.emptyBox}>
          <Ionicons name="football-outline" size={40} color={colors.textLight} />
          <Text style={styles.empty}>{t('matches.noMatches')}</Text>
        </View>
      ) : (
        <SectionList
          sections={gridSections}
          keyExtractor={(row) => row.map((m) => m.id).join('-')}
          ListHeaderComponent={listHeader}
          ListEmptyComponent={<Text style={styles.empty}>{t('matches.noMatchesInLeague')}</Text>}
          refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} />}
          contentContainerStyle={{ paddingHorizontal: sidePadding, paddingBottom: listPaddingBottom }}
          stickySectionHeadersEnabled={false}
          renderSectionHeader={({ section }) => {
            const isCollapsed = collapsedKeys.has(section.key);
            return (
              <TouchableOpacity
                style={[styles.sectionHeader, isCollapsed && styles.sectionHeaderCollapsed]}
                onPress={() => toggleSection(section.key)}
                activeOpacity={0.8}
              >
                <TeamAvatar name={section.title} logo={section.logo} size={28} />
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
                <View style={styles.countBadge}>
                  <Text style={styles.countBadgeText}>{section.total}</Text>
                </View>
                <Ionicons
                  name={isCollapsed ? 'chevron-down' : 'chevron-up'}
                  size={18}
                  color={colors.textMuted}
                />
              </TouchableOpacity>
            );
          }}
          renderItem={({ item: row }) => (
            <View style={styles.gridRow}>
              {row.map((item) => (
                <View key={item.id} style={styles.gridCell}>
                  <CompactMatchRow
                    match={item}
                    selectedSelection={selections[item.id]}
                    onSelectMl={(option) => handleSelectMl(item, option)}
                    onOpenDetail={() =>
                      navigation.navigate('MatchDetail', { matchId: item.id, couponMode: true })
                    }
                    oddsPending={isOddsPending(item)}
                    showCompetition={false}
                  />
                </View>
              ))}
              {Array.from({ length: columns - row.length }).map((_, i) => (
                <View key={`pad-${i}`} style={styles.gridCell} />
              ))}
            </View>
          )}
        />
      )}

      {showPicker && (
        <PlayAreaPicker
          visible={pickerOpen}
          leagues={pickableLeagues}
          selectedLeagueId={pickedLeague?.id ?? null}
          onSelect={pickArea}
          onLocked={openPremium}
          onClose={() => setPickerOpen(false)}
        />
      )}

      {canBet && pendingCount > 0 && (
        <CouponBottomSheet
          areaName={leagueName}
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
          onClear={clearCouponSelections}
          onConfirm={handleConfirm}
        />
      )}
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    headerBlock: { paddingTop: spacing.md, gap: spacing.md, marginBottom: spacing.xs },
    contextCard: {
      backgroundColor: colors.hero,
      borderRadius: radius.lg,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
    },
    contextRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
    changeBtn: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 6,
      paddingHorizontal: spacing.md,
      paddingVertical: 8,
      borderRadius: radius.full,
      backgroundColor: 'rgba(255,255,255,0.16)',
      borderWidth: 1,
      borderColor: 'rgba(255,255,255,0.28)',
    },
    changeText: { color: colors.onHero, fontSize: 14, fontWeight: '800' },
    contextFooter: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      marginTop: spacing.md,
      paddingTop: spacing.sm,
      borderTopWidth: 1,
      borderTopColor: 'rgba(255,255,255,0.14)',
    },
    footerItem: { flexDirection: 'row', alignItems: 'center', gap: 4 },
    footerStrong: { color: colors.onHero, fontSize: 15, fontWeight: '800' },
    footerMuted: { color: colors.onHeroMuted, fontSize: 12, fontWeight: '600' },
    hint: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      marginTop: -spacing.xs,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      borderRadius: radius.md,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.primary,
    },
    hintArrow: {
      position: 'absolute',
      top: -7,
      left: 28,
      width: 12,
      height: 12,
      backgroundColor: colors.card,
      borderLeftWidth: 1,
      borderTopWidth: 1,
      borderColor: colors.primary,
      transform: [{ rotate: '45deg' }],
    },
    hintText: { flex: 1, fontSize: 13, lineHeight: 18, color: colors.text, fontWeight: '600' },
    toast: {
      position: 'absolute',
      left: spacing.lg,
      right: spacing.lg,
      zIndex: 20,
      elevation: 6,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm + 2,
      borderRadius: radius.md,
      backgroundColor: colors.hero,
      alignSelf: 'center',
      maxWidth: 560,
      shadowColor: '#000',
      shadowOpacity: 0.2,
      shadowRadius: 10,
      shadowOffset: { width: 0, height: 4 },
    },
    toastText: { flex: 1, color: colors.onHero, fontSize: 14, fontWeight: '700' },
    contextLeft: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, flex: 1 },
    contextText: { flex: 1, marginRight: spacing.sm },
    contextIcon: {
      width: 34,
      height: 34,
      borderRadius: 17,
      backgroundColor: 'rgba(255,255,255,0.14)',
      alignItems: 'center',
      justifyContent: 'center',
    },
    contextLabel: { color: colors.onHeroMuted, fontSize: 11, fontWeight: '700', textTransform: 'uppercase', letterSpacing: 0.6 },
    contextTitle: { color: colors.onHero, fontSize: 17, fontWeight: '800', flexShrink: 1 },
    balancePill: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      backgroundColor: colors.surface,
      borderRadius: radius.full,
      paddingHorizontal: spacing.md,
      paddingVertical: 6,
    },
    balanceText: { fontSize: 15, fontWeight: '800', color: colors.primary },
    balanceUnit: { fontSize: 11, fontWeight: '600', color: colors.textMuted },
    banner: {
      backgroundColor: colors.successBg,
      padding: spacing.sm,
      marginHorizontal: spacing.md,
      marginTop: spacing.sm,
      borderRadius: radius.md,
    },
    bannerWaiting: { backgroundColor: colors.warningBg },
    bannerText: { color: colors.primary, fontWeight: '600', textAlign: 'center', fontSize: 13 },
    chips: { gap: spacing.sm, paddingRight: spacing.lg },
    chip: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 6,
      paddingLeft: spacing.md,
      paddingRight: 6,
      paddingVertical: 6,
      borderRadius: radius.full,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.card,
      maxWidth: 240,
    },
    chipActive: { backgroundColor: colors.primary, borderColor: colors.primary },
    chipText: { fontSize: 13, fontWeight: '700', color: colors.text, flexShrink: 1 },
    chipTextActive: { color: colors.textInverse },
    chipCount: {
      minWidth: 22,
      paddingHorizontal: 6,
      height: 22,
      borderRadius: 11,
      backgroundColor: colors.background,
      alignItems: 'center',
      justifyContent: 'center',
    },
    chipCountActive: { backgroundColor: 'rgba(255,255,255,0.18)' },
    chipCountText: { fontSize: 11, fontWeight: '800', color: colors.textSecondary },
    toggleAll: { flexDirection: 'row', alignItems: 'center', gap: 4, alignSelf: 'flex-end' },
    toggleAllText: { fontSize: 12, fontWeight: '700', color: colors.primary },
    sectionHeader: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      paddingVertical: spacing.md,
      marginTop: spacing.md,
      marginBottom: spacing.sm,
    },
    sectionHeaderCollapsed: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      paddingHorizontal: spacing.md,
      marginBottom: 0,
    },
    sectionTitleBox: { flex: 1 },
    sectionTitle: { fontSize: 16, fontWeight: '800', color: colors.text },
    sectionCountry: { fontSize: 12, fontWeight: '600', color: colors.textMuted, marginTop: 1 },
    countBadge: {
      minWidth: 26,
      height: 22,
      paddingHorizontal: 8,
      borderRadius: 11,
      backgroundColor: colors.primaryMuted,
      alignItems: 'center',
      justifyContent: 'center',
    },
    countBadgeText: { fontSize: 12, fontWeight: '800', color: colors.primary },
    gridRow: { flexDirection: 'row', gap: spacing.md, marginBottom: spacing.md },
    gridCell: { flex: 1, minWidth: 0 },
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
    emptyBox: { alignItems: 'center', marginTop: spacing.xxxl, gap: spacing.md },
    empty: { color: colors.textLight, marginTop: spacing.lg, textAlign: 'center', fontSize: 14 },
  });
