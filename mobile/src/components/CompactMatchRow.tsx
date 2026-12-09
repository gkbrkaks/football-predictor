import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import type { CouponSelectionInput, Match, OddsOption } from '../types';
import { formatKickoff } from '../utils/format';
import { isMatchWinnerMarket } from '../utils/oddsLayout';
import { OddsButton, TeamAvatar } from './ui';

interface Props {
  match: Match;
  selectedSelection?: CouponSelectionInput | null;
  onSelectMl: (option: OddsOption) => void;
  onOpenDetail: () => void;
  /** Odds are being fetched in the background: show a spinner instead of "-". */
  oddsPending?: boolean;
  /** Hide the league line when cards are already grouped under a league header. */
  showCompetition?: boolean;
  /** Overrides the default kickoff text. */
  kickoffLabel?: string;
}

type MlSide = 'home' | 'draw' | 'away';
const ML_LABELS: Record<MlSide, string> = { home: '1', draw: 'X', away: '2' };
const PICK_BY_SIDE: Record<MlSide, string> = { home: 'H', draw: 'D', away: 'A' };

/** Match card: kickoff, both teams with crests, 1-X-2 odds and a link to all markets. */
export function CompactMatchRow({
  match,
  selectedSelection,
  onSelectMl,
  onOpenDetail,
  oddsPending = false,
  showCompetition = true,
  kickoffLabel,
}: Props) {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);

  const locked = match.predictionLocked || match.submitted;
  const isLive = match.status === 'LIVE';
  const ml = match.mlOdds;
  const extraMarkets = ml && ml.marketCount > 1 ? ml.marketCount - 1 : 0;
  // a pick on another market of this match (e.g. BTTS) is shown as a tag instead of a 1X2 highlight
  const otherPick =
    selectedSelection && !isMatchWinnerMarket(selectedSelection.marketName) ? selectedSelection : null;

  const isSelected = (side: MlSide) =>
    !otherPick &&
    (selectedSelection?.outcome === side || selectedSelection?.pick === PICK_BY_SIDE[side]);

  return (
    <View style={[styles.card, selectedSelection && styles.cardSelected]}>
      <TouchableOpacity onPress={onOpenDetail} activeOpacity={0.85}>
        <View style={styles.topRow}>
          {isLive ? (
            <View style={[styles.pill, styles.livePill]}>
              <View style={styles.liveDot} />
              <Text style={styles.liveText}>{t('common.live')}</Text>
            </View>
          ) : (
            <View style={styles.pill}>
              <Ionicons name="time-outline" size={12} color={colors.textMuted} />
              <Text style={styles.pillText}>
                {kickoffLabel ?? formatKickoff(match.kickoffAt, dateLocale, t)}
              </Text>
            </View>
          )}
          {showCompetition && !!match.competitionName && (
            <Text style={styles.competition} numberOfLines={1}>
              {match.competitionName}
            </Text>
          )}
          <View style={styles.flex} />
          <View style={styles.moreLink}>
            {extraMarkets > 0 && <Text style={styles.moreText}>+{extraMarkets}</Text>}
            <Ionicons name="chevron-forward" size={16} color={colors.primary} />
          </View>
        </View>

        <View style={styles.body}>
          <View style={styles.teams}>
            {[
              { name: match.homeTeam, logo: match.homeLogo, score: match.homeScore },
              { name: match.awayTeam, logo: match.awayLogo, score: match.awayScore },
            ].map((team) => (
              <View key={team.name} style={styles.teamRow}>
                <TeamAvatar name={team.name} logo={team.logo} size={20} />
                <Text style={styles.teamName} numberOfLines={1}>
                  {team.name}
                </Text>
                {isLive && team.score != null && <Text style={styles.score}>{team.score}</Text>}
              </View>
            ))}
          </View>
          <View style={styles.oddsRow}>
            {(['home', 'draw', 'away'] as MlSide[]).map((side) => {
              const option = ml?.[side] ?? null;
              return (
                <View key={side} style={styles.oddsCell}>
                  <OddsButton
                    label={ML_LABELS[side]}
                    odds={option?.odds}
                    previousOdds={option?.previousOdds}
                    selected={isSelected(side)}
                    disabled={locked}
                    pending={oddsPending}
                    onPress={option ? () => onSelectMl(option) : undefined}
                  />
                </View>
              );
            })}
          </View>
        </View>
      </TouchableOpacity>

      {otherPick && (
        <View style={styles.otherPick}>
          <Ionicons name="checkmark-circle" size={14} color={colors.onSelection} />
          <Text style={styles.otherPickText} numberOfLines={1}>
            {otherPick.selectionLabel}
          </Text>
          <Text style={styles.otherPickOdds}>{otherPick.odds.toFixed(2)}</Text>
        </View>
      )}

    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      paddingHorizontal: spacing.md,
      paddingVertical: spacing.sm + 2,
      gap: 6,
    },
    cardSelected: { borderColor: colors.selectionBorder },
    flex: { flex: 1 },
    topRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    pill: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      backgroundColor: colors.background,
      borderRadius: radius.full,
      paddingHorizontal: 8,
      paddingVertical: 3,
    },
    pillText: { fontSize: 11, fontWeight: '700', color: colors.textSecondary },
    livePill: { backgroundColor: colors.dangerSoft },
    liveDot: { width: 6, height: 6, borderRadius: 3, backgroundColor: colors.live },
    liveText: { fontSize: 10, fontWeight: '800', color: colors.live, letterSpacing: 0.5 },
    competition: { fontSize: 11, fontWeight: '600', color: colors.textMuted, flexShrink: 1 },
    moreLink: { flexDirection: 'row', alignItems: 'center', gap: 2 },
    moreText: { fontSize: 12, fontWeight: '800', color: colors.primary },
    body: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginTop: spacing.sm },
    teams: { flex: 1, gap: 8, minWidth: 0 },
    teamRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    teamName: { flex: 1, fontSize: 14, fontWeight: '700', color: colors.text },
    score: { fontSize: 16, fontWeight: '800', color: colors.text, minWidth: 20, textAlign: 'right' },
    otherPick: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 6,
      alignSelf: 'flex-start',
      backgroundColor: colors.selection,
      borderRadius: radius.sm,
      paddingHorizontal: 8,
      paddingVertical: 4,
      maxWidth: '100%',
    },
    otherPickText: { fontSize: 12, fontWeight: '700', color: colors.onSelection, flexShrink: 1 },
    otherPickOdds: { fontSize: 12, fontWeight: '800', color: colors.onSelection },
    oddsRow: { flexDirection: 'row', gap: 6 },
    oddsCell: { width: 54, flexDirection: 'row' },
  });
}
