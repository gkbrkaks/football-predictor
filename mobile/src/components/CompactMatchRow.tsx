import { useMemo } from 'react';
import { ActivityIndicator, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import type { CouponSelectionInput, Match, OddsOption } from '../types';

interface Props {
  match: Match;
  selectedSelection?: CouponSelectionInput | null;
  onSelectMl: (option: OddsOption) => void;
  onOpenDetail: () => void;
  /** Odds are being fetched in the background: show a spinner instead of "-". */
  oddsPending?: boolean;
  /** Hide the league line when rows are already grouped under a league header. */
  showCompetition?: boolean;
  /** Overrides the default kickoff text (e.g. to include the weekday). */
  kickoffLabel?: string;
}

type MlSide = 'home' | 'draw' | 'away';

const ML_LABELS: Record<MlSide, string> = {
  home: 'MS 1',
  draw: 'MS X',
  away: 'MS 2',
};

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
  const ml = match.mlOdds;
  const kickoff = new Date(match.kickoffAt).toLocaleString(dateLocale, {
    day: 'numeric',
    month: 'short',
    hour: '2-digit',
    minute: '2-digit',
  });

  const renderMlButton = (side: MlSide, option?: OddsOption | null) => {
    const selected =
      selectedSelection?.outcome === side ||
      (side === 'home' && selectedSelection?.pick === 'H') ||
      (side === 'draw' && selectedSelection?.pick === 'D') ||
      (side === 'away' && selectedSelection?.pick === 'A');

    if (!option) {
      return (
        <View key={side} style={[styles.oddsBtn, !oddsPending && styles.oddsBtnDisabled]}>
          <Text style={styles.oddsBtnLabel}>{ML_LABELS[side]}</Text>
          {oddsPending ? (
            <ActivityIndicator size="small" color={colors.textMuted} style={{ marginTop: 2 }} />
          ) : (
            <Text style={styles.oddsBtnValue}>-</Text>
          )}
        </View>
      );
    }

    const movement =
      option.previousOdds != null && option.previousOdds !== option.odds
        ? option.odds > option.previousOdds
          ? 'up'
          : 'down'
        : null;

    return (
      <TouchableOpacity
        key={side}
        style={[styles.oddsBtn, selected && styles.oddsBtnSelected]}
        disabled={locked}
        onPress={() => onSelectMl(option)}
        activeOpacity={0.8}
      >
        <Text style={[styles.oddsBtnLabel, selected && styles.oddsBtnLabelSelected]}>
          {ML_LABELS[side]}
        </Text>
        <Text style={[styles.oddsBtnValue, selected && styles.oddsBtnValueSelected]}>
          {movement && (
            <Text style={movement === 'up' ? styles.moveUp : styles.moveDown}>
              {movement === 'up' ? '▲ ' : '▼ '}
            </Text>
          )}
          {option.odds.toFixed(2)}
        </Text>
      </TouchableOpacity>
    );
  };

  return (
    <View style={[styles.row, selectedSelection && styles.rowSelected]}>
      <TouchableOpacity style={styles.infoArea} onPress={onOpenDetail} activeOpacity={0.85}>
        {showCompetition && !!match.competitionName && (
          <Text style={styles.competition} numberOfLines={1}>
            {match.competitionCountry ? `${match.competitionCountry} · ` : ''}
            {match.competitionName}
          </Text>
        )}
        <View style={styles.infoTop}>
          <Text style={styles.teams} numberOfLines={1}>
            {match.homeTeam} - {match.awayTeam}
          </Text>
          <Text style={styles.time}>{kickoffLabel ?? kickoff}</Text>
        </View>
      </TouchableOpacity>

      <View style={styles.oddsRow}>
        {renderMlButton('home', ml?.home)}
        {renderMlButton('draw', ml?.draw)}
        {renderMlButton('away', ml?.away)}
        <TouchableOpacity style={styles.allBtn} onPress={onOpenDetail} activeOpacity={0.85}>
          <Text style={styles.allBtnLabel}>{t('matches.allOdds')}</Text>
          {ml && ml.marketCount > 0 && (
            <Text style={styles.allBtnCount}>+{ml.marketCount}</Text>
          )}
        </TouchableOpacity>
      </View>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    row: {
      backgroundColor: colors.card,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
      paddingVertical: spacing.sm,
      paddingHorizontal: spacing.md,
    },
    rowSelected: {
      backgroundColor: colors.primaryMuted,
    },
    infoArea: {
      marginBottom: spacing.sm,
    },
    infoTop: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      gap: spacing.sm,
    },
    teams: {
      flex: 1,
      fontSize: 14,
      fontWeight: '700',
      color: colors.text,
    },
    time: {
      fontSize: 11,
      fontWeight: '600',
      color: colors.textMuted,
    },
    competition: {
      fontSize: 10,
      fontWeight: '600',
      color: colors.textMuted,
      marginBottom: 2,
    },
    moveUp: {
      fontSize: 9,
      color: colors.success,
    },
    moveDown: {
      fontSize: 9,
      color: colors.danger,
    },
    oddsRow: {
      flexDirection: 'row',
      gap: 4,
      alignItems: 'stretch',
    },
    oddsBtn: {
      flex: 1,
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.sm,
      paddingVertical: 6,
      alignItems: 'center',
      minHeight: 44,
      justifyContent: 'center',
    },
    oddsBtnDisabled: {
      opacity: 0.45,
    },
    oddsBtnSelected: {
      backgroundColor: '#F5C400',
      borderColor: '#E5B800',
    },
    oddsBtnLabel: {
      fontSize: 10,
      fontWeight: '700',
      color: colors.textSecondary,
    },
    oddsBtnLabelSelected: {
      color: '#1a1a1a',
    },
    oddsBtnValue: {
      fontSize: 13,
      fontWeight: '800',
      color: colors.text,
      marginTop: 2,
    },
    oddsBtnValueSelected: {
      color: '#1a1a1a',
    },
    allBtn: {
      width: 52,
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.sm,
      alignItems: 'center',
      justifyContent: 'center',
      paddingVertical: 4,
    },
    allBtnLabel: {
      fontSize: 10,
      fontWeight: '700',
      color: colors.primary,
    },
    allBtnCount: {
      fontSize: 11,
      fontWeight: '800',
      color: colors.text,
      marginTop: 1,
    },
  });
}
