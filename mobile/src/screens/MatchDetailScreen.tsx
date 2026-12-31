import { useCallback, useEffect, useMemo, useState } from 'react';
import { useFloatingBottomInset } from '../hooks/useFloatingBottomInset';
import {
  Alert,
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { LoadingScreen, OddsButton, TeamAvatar } from '../components/ui';
import { formatKickoff } from '../utils/format';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { extractError } from '../utils/errors';
import { oddsOptionToSelection } from '../utils/couponSelection';
import {
  filterDisplayMarkets,
  getFilterLabel,
  MARKET_FILTERS,
  prepareDisplayMarkets,
  shortOutcomeLabel,
  sortOptionsForGrid,
  type DisplayMarket,
  type MarketFilter,
} from '../utils/oddsLayout';
import { demoService } from '../services/demoService';
import { matchService } from '../services/matchService';
import { useCouponDraft } from '../stores/couponDraft';
import { useGuest } from '../auth/GuestContext';
import type { Match, MatchOdds, OddsOption } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';

type Route = RouteProp<MatchesStackParamList & RootStackParamList, 'MatchDetail'>;

export function MatchDetailScreen() {
  const route = useRoute<Route>();
  const navigation = useNavigation<NativeStackNavigationProp<MatchesStackParamList>>();
  const { matchId, couponMode = false } = route.params;
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const bottomInset = useFloatingBottomInset();

  const [match, setMatch] = useState<Match | null>(null);
  const [odds, setOdds] = useState<MatchOdds | null>(null);
  const [selectedKey, setSelectedKey] = useState<string | null>(null);
  const [activeFilter, setActiveFilter] = useState<MarketFilter>('all');
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});
  const [loading, setLoading] = useState(true);
  const [oddsLoading, setOddsLoading] = useState(false);
  const [oddsError, setOddsError] = useState<string | null>(null);
  const [canBet, setCanBet] = useState(true);

  const { selections, upsertSelection, removeSelection } = useCouponDraft();
  const { isGuest, requireAccount } = useGuest();
  const existingSelection = selections[matchId];

  const loadOdds = useCallback(async () => {
    setOddsLoading(true);
    setOddsError(null);
    try {
      const oddsRes = await matchService.getOdds(matchId);
      setOdds(oddsRes.data);
    } catch (e) {
      setOdds(null);
      setOddsError(extractError(e));
    } finally {
      setOddsLoading(false);
    }
  }, [matchId]);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [matchRes, demoRes] = await Promise.all([
        matchService.get(matchId),
        demoService.status().catch(() => null),
      ]);
      const m = matchRes.data;
      setMatch(m);
      if (demoRes?.data.enabled) {
        setCanBet(demoRes.data.phase === 'BETTING');
      } else {
        setCanBet(!m.predictionLocked && m.status === 'SCHEDULED');
      }
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setLoading(false);
    }
    loadOdds();
  }, [matchId, t, loadOdds]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    if (oddsLoading) return;
    if (odds && odds.markets.length > 0) return;
    const timer = setInterval(loadOdds, 60_000); // odds arrive with the background job, not on request
    return () => clearInterval(timer);
  }, [odds, oddsLoading, loadOdds]);

  useEffect(() => {
    setSelectedKey(existingSelection?.selectionKey ?? null);
  }, [existingSelection?.selectionKey]);

  const displayMarkets = useMemo(
    () => (odds ? prepareDisplayMarkets(odds.markets) : []),
    [odds]
  );

  const filteredMarkets = useMemo(
    () => filterDisplayMarkets(displayMarkets, activeFilter),
    [displayMarkets, activeFilter]
  );

  const selectedOption = useMemo(() => {
    if (!odds || !selectedKey) return null;
    for (const market of odds.markets) {
      const found = market.options.find((o) => o.key === selectedKey);
      if (found) return found;
    }
    return null;
  }, [odds, selectedKey]);

  const locked = !canBet || !!match?.predictionLocked || !!match?.submitted;

  const toggleCollapsed = (marketName: string) => {
    setCollapsed((prev) => ({ ...prev, [marketName]: !prev[marketName] }));
  };

  const handleSelect = (option: OddsOption) => {
    if (locked || !match) return;
    if (!couponMode) {
      setSelectedKey((current) => (current === option.key ? null : option.key));
      return;
    }
    // one tap adds the odds to the coupon; tapping the same odds again takes the match off the coupon
    if (existingSelection?.selectionKey === option.key) {
      setSelectedKey(null);
      removeSelection(match.id);
      return;
    }
    setSelectedKey(option.key);
    upsertSelection(oddsOptionToSelection(match.id, match.homeTeam, match.awayTeam, option));
    if (isGuest) requireAccount('pick', { once: true });
  };

  const couponEntries = Object.values(selections);
  const couponOdds = couponEntries.reduce((acc, e) => acc * e.odds, 1);

  if (loading || !match) return <LoadingScreen />;

  return (
    <View style={styles.root}>
      <ScrollView
        style={styles.container}
        contentContainerStyle={[styles.content, couponMode && { paddingBottom: 110 + bottomInset }]}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.readable}>
        <View style={styles.hero}>
          {!!match.competitionName && (
            <View style={styles.heroLeague}>
              <TeamAvatar name={match.competitionName} logo={match.competitionLogo} size={18} />
              <Text style={styles.heroLeagueText} numberOfLines={1}>
                {match.competitionCountry ? `${match.competitionCountry} · ` : ''}
                {match.competitionName}
              </Text>
            </View>
          )}
          <View style={styles.heroTeams}>
            <View style={styles.heroTeam}>
              <TeamAvatar name={match.homeTeam} logo={match.homeLogo} size={52} />
              <Text style={styles.heroTeamName} numberOfLines={2}>{match.homeTeam}</Text>
            </View>
            <View style={styles.heroCenter}>
              {match.status === 'LIVE' || match.status === 'FINISHED' ? (
                <Text style={styles.heroScore}>
                  {match.homeScore ?? 0} - {match.awayScore ?? 0}
                </Text>
              ) : (
                <Text style={styles.heroVs}>{t('common.vs').toUpperCase()}</Text>
              )}
              <View style={styles.heroTime}>
                <Text style={styles.heroTimeText}>{formatKickoff(match.kickoffAt, dateLocale, t)}</Text>
              </View>
            </View>
            <View style={styles.heroTeam}>
              <TeamAvatar name={match.awayTeam} logo={match.awayLogo} size={52} />
              <Text style={styles.heroTeamName} numberOfLines={2}>{match.awayTeam}</Text>
            </View>
          </View>
        </View>

        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.filterRow}
        >
          {MARKET_FILTERS.map((filter) => {
            const active = activeFilter === filter;
            return (
              <TouchableOpacity
                key={filter}
                style={[styles.filterChip, active && styles.filterChipActive]}
                onPress={() => setActiveFilter(filter)}
              >
                <Text style={[styles.filterChipText, active && styles.filterChipTextActive]}>
                  {getFilterLabel(filter)}
                </Text>
              </TouchableOpacity>
            );
          })}
        </ScrollView>

        {oddsLoading ? (
          <View style={styles.oddsLoadingBox}>
            <ActivityIndicator size="large" color={colors.primary} />
            <Text style={styles.oddsLoadingText}>{t('matchDetail.loadingOdds')}</Text>
            <Text style={styles.oddsLoadingHint}>{t('matchDetail.loadingOddsHint')}</Text>
          </View>
        ) : oddsError && filteredMarkets.length === 0 ? (
          <View style={styles.oddsErrorBox}>
            <Text style={styles.oddsErrorText}>{oddsError}</Text>
            <TouchableOpacity style={styles.retryBtn} onPress={loadOdds}>
              <Text style={styles.retryBtnText}>{t('common.retry')}</Text>
            </TouchableOpacity>
          </View>
        ) : filteredMarkets.length === 0 ? (
          <View style={styles.oddsLoadingBox}>
            <ActivityIndicator size="large" color={colors.primary} />
            <Text style={styles.oddsLoadingText}>{t('matchDetail.loadingOdds')}</Text>
            <Text style={styles.oddsLoadingHint}>{t('matchDetail.loadingOddsHint')}</Text>
          </View>
        ) : (
          filteredMarkets.map((market) => (
            <MarketSection
              key={market.marketName}
              market={market}
              collapsed={!!collapsed[market.marketName]}
              selectedKey={selectedKey}
              locked={locked}
              onToggle={() => toggleCollapsed(market.marketName)}
              onSelect={handleSelect}
              styles={styles}
              colors={colors}
            />
          ))
        )}
        </View>
      </ScrollView>

      {couponMode && !locked && (
        <View style={[styles.footer, { paddingBottom: spacing.md + bottomInset }]}>
          <View style={styles.footerInner}>
          {existingSelection && selectedOption ? (
            <View style={styles.footerPick}>
              <Text style={styles.footerPickLabel} numberOfLines={1}>
                {shortOutcomeLabel(selectedOption.marketName, selectedOption)}
              </Text>
              <Text style={styles.footerPickOdds}>{selectedOption.odds.toFixed(2)}</Text>
            </View>
          ) : (
            <Text style={styles.footerHint}>{t('matchDetail.oddsHint')}</Text>
          )}
          <TouchableOpacity
            style={[styles.footerBtn, couponEntries.length === 0 && styles.footerBtnDisabled]}
            disabled={couponEntries.length === 0}
            onPress={() => navigation.goBack()}
          >
            <Text style={styles.footerBtnText}>{t('matchDetail.goToCoupon')}</Text>
            {couponEntries.length > 0 && (
              <Text style={styles.footerBtnSub}>
                {t('home.couponBar', { count: couponEntries.length, odds: couponOdds.toFixed(2) })}
              </Text>
            )}
          </TouchableOpacity>
          </View>
        </View>
      )}
    </View>
  );
}

function MarketSection({
  market,
  collapsed,
  selectedKey,
  locked,
  onToggle,
  onSelect,
  styles,
  colors,
}: {
  market: DisplayMarket;
  collapsed: boolean;
  selectedKey: string | null;
  locked: boolean;
  onToggle: () => void;
  onSelect: (option: OddsOption) => void;
  styles: ReturnType<typeof createStyles>;
  colors: ReturnType<typeof useTheme>['colors'];
}) {
  const count = market.layout === 'pairs'
    ? (market.pairs?.length ?? 0) * 2
    : market.options.length;

  return (
    <View style={styles.marketCard}>
      <TouchableOpacity style={styles.marketHeader} onPress={onToggle} activeOpacity={0.8}>
        <View style={styles.marketHeaderLeft}>
          <Text style={styles.marketTitle}>{market.displayName}</Text>
          <View style={styles.marketBadge}>
            <Text style={styles.marketBadgeText}>{count}</Text>
          </View>
        </View>
        <Ionicons
          name={collapsed ? 'chevron-down' : 'chevron-up'}
          size={18}
          color={colors.textMuted}
        />
      </TouchableOpacity>

      {!collapsed && (
        <View style={styles.marketBody}>
          {market.layout === 'scores' && market.scoreColumns ? (
            <View style={styles.scoreColumns}>
              {market.scoreColumns.map((column, i) => (
                <View key={i} style={styles.scoreColumn}>
                  <Text style={styles.scoreColumnTitle}>{['1', 'X', '2'][i]}</Text>
                  {column.map((option) => (
                    <View key={option.key} style={styles.scoreCell}>
                      <OddsButton
                        label={option.outcome}
                        odds={option.odds}
                        previousOdds={option.previousOdds}
                        selected={selectedKey === option.key}
                        disabled={locked}
                        onPress={() => onSelect(option)}
                      />
                    </View>
                  ))}
                </View>
              ))}
            </View>
          ) : market.layout === 'pairs' && market.pairs ? (
            market.pairs.map((pair) => (
              <View key={pair.lineLabel} style={styles.pairBlock}>
                {pair.left && (
                  <PairCell
                    label={shortOutcomeLabel(market.marketName, pair.left)}
                    option={pair.left}
                    selected={selectedKey === pair.left.key}
                    locked={locked}
                    onPress={() => onSelect(pair.left!)}
                    styles={styles}
                  />
                )}
                {pair.right && (
                  <PairCell
                    label={shortOutcomeLabel(market.marketName, pair.right)}
                    option={pair.right}
                    selected={selectedKey === pair.right.key}
                    locked={locked}
                    onPress={() => onSelect(pair.right!)}
                    styles={styles}
                  />
                )}
              </View>
            ))
          ) : (
            <View
              style={[
                styles.grid,
                market.layout === 'grid3' ? styles.grid3 : styles.grid2,
              ]}
            >
              {sortOptionsForGrid(market.marketName, market.options).map((option) => (
                <OddsCell
                  key={option.key}
                  label={shortOutcomeLabel(market.marketName, option)}
                  option={option}
                  selected={selectedKey === option.key}
                  locked={locked}
                  onPress={() => onSelect(option)}
                  styles={styles}
                  wide={market.layout === 'grid2'}
                />
              ))}
            </View>
          )}
        </View>
      )}
    </View>
  );
}

function OddsCell({
  label,
  option,
  selected,
  locked,
  onPress,
  styles,
  wide,
}: {
  label: string;
  option: OddsOption;
  selected: boolean;
  locked: boolean;
  onPress: () => void;
  styles: ReturnType<typeof createStyles>;
  wide?: boolean;
}) {
  return (
    <View style={wide ? styles.cellWide : styles.cell}>
      <OddsButton
        label={label}
        odds={option.odds}
        previousOdds={option.previousOdds}
        selected={selected}
        disabled={locked}
        onPress={onPress}
      />
    </View>
  );
}

function PairCell({
  label,
  option,
  selected,
  locked,
  onPress,
}: {
  label: string;
  option: OddsOption;
  selected: boolean;
  locked: boolean;
  onPress: () => void;
  styles: ReturnType<typeof createStyles>;
}) {
  return (
    <OddsButton
      layout="inline"
      label={label}
      odds={option.odds}
      previousOdds={option.previousOdds}
      selected={selected}
      disabled={locked}
      onPress={onPress}
    />
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.background },
    container: { flex: 1 },
    content: { paddingBottom: spacing.xl },
    readable: { width: '100%', maxWidth: 760, alignSelf: 'center', paddingHorizontal: spacing.lg, gap: spacing.md, paddingTop: spacing.md },
    hero: {
      backgroundColor: colors.hero,
      borderRadius: radius.xl,
      paddingVertical: spacing.lg,
      paddingHorizontal: spacing.lg,
      gap: spacing.md,
    },
    heroLeague: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 6 },
    heroLeagueText: { color: colors.onHeroMuted, fontSize: 12, fontWeight: '700' },
    heroTeams: { flexDirection: 'row', alignItems: 'center' },
    heroTeam: { flex: 1, alignItems: 'center', gap: spacing.sm },
    heroTeamName: { color: colors.onHero, fontSize: 15, fontWeight: '800', textAlign: 'center' },
    heroCenter: { alignItems: 'center', gap: spacing.sm, paddingHorizontal: spacing.sm },
    heroVs: { color: colors.onHeroMuted, fontSize: 16, fontWeight: '800', letterSpacing: 1 },
    heroScore: { color: colors.onHero, fontSize: 28, fontWeight: '800' },
    heroTime: {
      backgroundColor: 'rgba(255,255,255,0.14)',
      borderRadius: radius.full,
      paddingHorizontal: 10,
      paddingVertical: 4,
    },
    heroTimeText: { color: colors.onHero, fontSize: 12, fontWeight: '700' },
    filterRow: { gap: spacing.sm },
    filterChip: {
      paddingHorizontal: spacing.lg,
      paddingVertical: 8,
      borderRadius: radius.full,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.card,
    },
    filterChipActive: { borderColor: colors.primary, backgroundColor: colors.primary },
    filterChipText: { fontSize: 13, fontWeight: '700', color: colors.textSecondary },
    filterChipTextActive: { color: colors.textInverse },
    emptyOdds: { color: colors.textLight, textAlign: 'center', marginTop: spacing.xxl },
    oddsLoadingBox: { alignItems: 'center', paddingVertical: spacing.xxl, gap: spacing.sm },
    oddsLoadingText: { color: colors.textMuted, fontSize: 14, fontWeight: '600' },
    oddsLoadingHint: { color: colors.textLight, fontSize: 12, textAlign: 'center' },
    oddsErrorBox: { alignItems: 'center', paddingVertical: spacing.xxl, gap: spacing.md },
    oddsErrorText: { color: colors.textMuted, fontSize: 14, textAlign: 'center' },
    retryBtn: {
      backgroundColor: colors.primary,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.sm,
      borderRadius: radius.md,
    },
    retryBtnText: { color: colors.textInverse, fontWeight: '700' },
    marketCard: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      overflow: 'hidden',
    },
    marketHeader: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
    },
    marketHeaderLeft: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, flex: 1 },
    marketBadge: {
      minWidth: 22,
      height: 20,
      paddingHorizontal: 6,
      borderRadius: 10,
      backgroundColor: colors.background,
      alignItems: 'center',
      justifyContent: 'center',
    },
    marketBadgeText: { color: colors.textMuted, fontSize: 11, fontWeight: '800' },
    marketTitle: { fontSize: 15, fontWeight: '800', color: colors.text },
    marketBody: { paddingHorizontal: spacing.md, paddingBottom: spacing.md, gap: spacing.sm },
    grid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    grid3: {},
    grid2: {},
    cell: { flexBasis: '30%', flexGrow: 1, flexDirection: 'row' },
    cellWide: { flexBasis: '45%', flexGrow: 1, flexDirection: 'row' },
    pairBlock: { flexDirection: 'row', gap: spacing.sm },
    scoreColumns: { flexDirection: 'row', gap: spacing.sm, alignItems: 'flex-start' },
    scoreColumn: { flex: 1, gap: spacing.sm },
    scoreCell: { flexDirection: 'row' },
    scoreColumnTitle: { textAlign: 'center', fontSize: 12, fontWeight: '800', color: colors.textMuted },
    footer: {
      position: 'absolute',
      left: 0,
      right: 0,
      bottom: 0,
      alignItems: 'center',
      backgroundColor: colors.surface,
      borderTopWidth: 1,
      borderTopColor: colors.borderLight,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
    },
    footerInner: { width: '100%', maxWidth: 760, flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    footerPick: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      backgroundColor: colors.selection,
      borderRadius: radius.md,
      paddingHorizontal: spacing.md,
      paddingVertical: 10,
    },
    footerPickLabel: { flex: 1, fontSize: 13, fontWeight: '800', color: colors.onSelection },
    footerPickOdds: { fontSize: 15, fontWeight: '800', color: colors.onSelection },
    footerHint: { flex: 1, fontSize: 13, color: colors.textMuted },
    footerBtn: {
      backgroundColor: colors.primary,
      borderRadius: radius.md,
      paddingVertical: 12,
      paddingHorizontal: spacing.xl,
      alignItems: 'center',
    },
    footerBtnDisabled: { opacity: 0.45 },
    footerBtnText: { color: colors.textInverse, fontWeight: '800', fontSize: 15 },
    footerBtnSub: { color: colors.textInverse, opacity: 0.85, fontSize: 11, fontWeight: '600', marginTop: 1 },
    disabled: { opacity: 0.45 },
  });
