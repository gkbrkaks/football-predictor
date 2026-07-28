import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert,
  ActivityIndicator,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { LoadingScreen } from '../components/ui';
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

  const [match, setMatch] = useState<Match | null>(null);
  const [odds, setOdds] = useState<MatchOdds | null>(null);
  const [selectedKey, setSelectedKey] = useState<string | null>(null);
  const [activeFilter, setActiveFilter] = useState<MarketFilter>('all');
  const [collapsed, setCollapsed] = useState<Record<string, boolean>>({});
  const [loading, setLoading] = useState(true);
  const [oddsLoading, setOddsLoading] = useState(false);
  const [oddsError, setOddsError] = useState<string | null>(null);
  const [canBet, setCanBet] = useState(true);

  const { selections, upsertSelection } = useCouponDraft();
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
    const timer = setInterval(loadOdds, 5000);
    return () => clearInterval(timer);
  }, [odds, oddsLoading, loadOdds]);

  useEffect(() => {
    if (existingSelection?.selectionKey) {
      setSelectedKey(existingSelection.selectionKey);
    }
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
    if (locked) return;
    setSelectedKey(option.key);
  };

  const handleConfirmSelection = () => {
    if (!match || !selectedOption) {
      Alert.alert(t('common.select'), t('matchDetail.pickOddRequired'));
      return;
    }

    upsertSelection(
      oddsOptionToSelection(match.id, match.homeTeam, match.awayTeam, selectedOption)
    );
    navigation.goBack();
  };

  if (loading || !match) return <LoadingScreen />;

  return (
    <View style={styles.root}>
      <ScrollView
        style={styles.container}
        contentContainerStyle={[styles.content, couponMode && styles.contentWithFooter]}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.matchHeader}>
          <Text style={styles.teamLine} numberOfLines={2}>
            {match.homeTeam} — {match.awayTeam}
          </Text>
          <Text style={styles.kickoff}>
            {new Date(match.kickoffAt).toLocaleString(dateLocale, {
              day: 'numeric',
              month: 'short',
              hour: '2-digit',
              minute: '2-digit',
            })}
          </Text>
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
      </ScrollView>

      {couponMode && !locked && (
        <View style={styles.footer}>
          {selectedOption ? (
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
            style={[styles.footerBtn, !selectedOption && styles.footerBtnDisabled]}
            disabled={!selectedOption}
            onPress={handleConfirmSelection}
          >
            <Text style={styles.footerBtnText}>
              {existingSelection ? t('matchDetail.updateCoupon') : t('matchDetail.addToCoupon')}
            </Text>
          </TouchableOpacity>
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
          <View style={styles.marketBadge}>
            <Text style={styles.marketBadgeText}>{Math.min(count, 9)}</Text>
          </View>
          <Text style={styles.marketTitle}>{market.displayName}</Text>
        </View>
        <Ionicons
          name={collapsed ? 'chevron-down' : 'chevron-up'}
          size={18}
          color={colors.textMuted}
        />
      </TouchableOpacity>

      {!collapsed && (
        <View style={styles.marketBody}>
          {market.layout === 'pairs' && market.pairs ? (
            market.pairs.map((pair) => (
              <View key={pair.lineLabel} style={styles.pairBlock}>
                {pair.under && (
                  <PairCell
                    label={shortOutcomeLabel(market.marketName, pair.under)}
                    option={pair.under}
                    selected={selectedKey === pair.under.key}
                    locked={locked}
                    onPress={() => onSelect(pair.under!)}
                    styles={styles}
                  />
                )}
                {pair.over && (
                  <PairCell
                    label={shortOutcomeLabel(market.marketName, pair.over)}
                    option={pair.over}
                    selected={selectedKey === pair.over.key}
                    locked={locked}
                    onPress={() => onSelect(pair.over!)}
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
    <TouchableOpacity
      style={[
        styles.oddsCell,
        wide && styles.oddsCellWide,
        selected && styles.oddsCellSelected,
        locked && styles.disabled,
      ]}
      disabled={locked}
      onPress={onPress}
      activeOpacity={0.85}
    >
      <Text style={[styles.oddsValue, selected && styles.oddsValueSelected]}>
        {option.odds.toFixed(2)}
      </Text>
      <View style={[styles.oddsLabelBar, selected && styles.oddsLabelBarSelected]}>
        <Text style={[styles.oddsLabel, selected && styles.oddsLabelSelected]}>{label}</Text>
      </View>
    </TouchableOpacity>
  );
}

function PairCell({
  label,
  option,
  selected,
  locked,
  onPress,
  styles,
}: {
  label: string;
  option: OddsOption;
  selected: boolean;
  locked: boolean;
  onPress: () => void;
  styles: ReturnType<typeof createStyles>;
}) {
  return (
    <View style={styles.pairRow}>
      <Text style={styles.pairLabel}>{label}</Text>
      <TouchableOpacity
        style={[styles.pairOddsBtn, selected && styles.oddsCellSelected, locked && styles.disabled]}
        disabled={locked}
        onPress={onPress}
        activeOpacity={0.85}
      >
        <Text style={[styles.pairOddsValue, selected && styles.oddsValueSelected]}>
          {option.odds.toFixed(2)}
        </Text>
      </TouchableOpacity>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
    root: { flex: 1, backgroundColor: colors.background },
    container: { flex: 1 },
    content: { paddingBottom: spacing.lg },
    contentWithFooter: { paddingBottom: 88 },
    matchHeader: {
      backgroundColor: colors.card,
      paddingVertical: spacing.sm,
      paddingHorizontal: spacing.md,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
    },
    teamLine: { fontSize: 14, fontWeight: '700', color: colors.text, textAlign: 'center' },
    kickoff: { fontSize: 11, color: colors.textMuted, marginTop: 2, textAlign: 'center' },
    filterRow: {
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.sm,
      gap: spacing.xs,
    },
    filterChip: {
      paddingHorizontal: spacing.md,
      paddingVertical: 6,
      borderRadius: radius.full,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.card,
      marginRight: spacing.xs,
    },
    filterChipActive: {
      borderColor: colors.primary,
      backgroundColor: colors.primaryMuted,
    },
    filterChipText: { fontSize: 12, fontWeight: '600', color: colors.textSecondary },
    filterChipTextActive: { color: colors.primary },
    emptyOdds: {
      color: colors.textLight,
      textAlign: 'center',
      marginTop: spacing.xxl,
      paddingHorizontal: spacing.lg,
    },
    oddsLoadingBox: {
      alignItems: 'center',
      paddingVertical: spacing.xl,
      gap: spacing.sm,
    },
    oddsLoadingText: { color: colors.textMuted, fontSize: 13 },
    oddsLoadingHint: { color: colors.textLight, fontSize: 11, textAlign: 'center', paddingHorizontal: spacing.lg },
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
      marginHorizontal: spacing.md,
      marginBottom: spacing.sm,
      borderRadius: radius.md,
      borderWidth: 1,
      borderColor: colors.borderLight,
      overflow: 'hidden',
    },
    marketHeader: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      paddingHorizontal: spacing.sm,
      paddingVertical: spacing.sm,
      backgroundColor: colors.surface,
    },
    marketHeaderLeft: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, flex: 1 },
    marketBadge: {
      width: 18,
      height: 18,
      borderRadius: 3,
      backgroundColor: colors.private,
      alignItems: 'center',
      justifyContent: 'center',
    },
    marketBadgeText: { color: '#fff', fontSize: 10, fontWeight: '800' },
    marketTitle: { fontSize: 13, fontWeight: '700', color: colors.text, flex: 1 },
    marketBody: { padding: spacing.xs, gap: spacing.xs },
    grid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    grid3: {},
    grid2: {},
    oddsCell: {
      width: '31%',
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.sm,
      overflow: 'hidden',
      backgroundColor: colors.card,
    },
    oddsCellWide: { width: '48%' },
    oddsCellSelected: {
      borderColor: colors.primary,
      borderWidth: 2,
    },
    oddsValue: {
      fontSize: 14,
      fontWeight: '800',
      color: colors.text,
      textAlign: 'center',
      paddingVertical: 6,
      backgroundColor: colors.card,
    },
    oddsValueSelected: { color: colors.primary },
    oddsLabelBar: {
      backgroundColor: colors.background,
      paddingVertical: 6,
      alignItems: 'center',
      borderTopWidth: 1,
      borderTopColor: colors.borderLight,
    },
    oddsLabelBarSelected: { backgroundColor: colors.primaryMuted },
    oddsLabel: { fontSize: 11, fontWeight: '600', color: colors.textSecondary },
    oddsLabelSelected: { color: colors.primary },
    pairBlock: {
      flexDirection: 'row',
      gap: spacing.sm,
    },
    pairRow: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      borderWidth: 1,
      borderColor: colors.borderLight,
      borderRadius: radius.sm,
      paddingLeft: spacing.md,
      paddingVertical: spacing.xs,
      backgroundColor: colors.card,
    },
    pairLabel: { fontSize: 13, fontWeight: '600', color: colors.text, flex: 1 },
    pairOddsBtn: {
      minWidth: 64,
      paddingVertical: spacing.sm,
      paddingHorizontal: spacing.md,
      borderLeftWidth: 1,
      borderLeftColor: colors.borderLight,
      alignItems: 'center',
      justifyContent: 'center',
    },
    pairOddsValue: { fontSize: 15, fontWeight: '800', color: colors.text },
    footer: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm,
      backgroundColor: colors.surface,
      borderTopWidth: 1,
      borderTopColor: colors.borderLight,
    },
    footerPick: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      backgroundColor: '#F5C400',
      borderRadius: radius.sm,
      paddingHorizontal: spacing.sm,
      paddingVertical: 8,
    },
    footerPickLabel: { flex: 1, fontSize: 12, fontWeight: '700', color: '#1a1a1a' },
    footerPickOdds: { fontSize: 14, fontWeight: '800', color: '#1a1a1a' },
    footerHint: { flex: 1, fontSize: 12, color: colors.textMuted },
    footerBtn: {
      backgroundColor: colors.primary,
      borderRadius: radius.md,
      paddingVertical: spacing.sm,
      paddingHorizontal: spacing.lg,
      alignItems: 'center',
    },
    footerBtnDisabled: { opacity: 0.45 },
    footerBtnText: { color: colors.textInverse, fontWeight: '700', fontSize: 14 },
    disabled: { opacity: 0.45 },
  });
