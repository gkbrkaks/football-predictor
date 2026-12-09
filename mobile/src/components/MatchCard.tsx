import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import type { CouponSelectionInput, Match } from '../types';

interface Props {
  match: Match;
  selectedSelection?: CouponSelectionInput | null;
  onPress?: () => void;
}

export function MatchCard({ match, selectedSelection, onPress }: Props) {
  const { t, dateLocale } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);

  const locked = match.predictionLocked || match.submitted;
  const kickoff = new Date(match.kickoffAt).toLocaleString(dateLocale, {
    day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit',
  });

  return (
    <TouchableOpacity
      style={[styles.card, selectedSelection && styles.selectedCard, match.submitted && styles.submitted]}
      onPress={onPress}
      activeOpacity={onPress ? 0.85 : 1}
      disabled={!onPress}
    >
      <View style={styles.topRow}>
        <View style={{ flex: 1 }}>
          <Text style={styles.homeTeam}>{match.homeTeam}</Text>
          <Text style={styles.vs}>{t('common.vs')}</Text>
          <Text style={styles.awayTeam}>{match.awayTeam}</Text>
        </View>
        {(match.submitted || selectedSelection) && (
          <View style={styles.playedBadge}>
            <Ionicons name="checkmark-circle" size={14} color={colors.success} />
            <Text style={styles.playedText}>
              {selectedSelection ? t('matchDetail.selected') : t('matchDetail.predicted')}
            </Text>
          </View>
        )}
      </View>

      <View style={styles.metaRow}>
        <Ionicons name="time-outline" size={13} color={colors.textLight} />
        <Text style={styles.meta}>{kickoff}</Text>
        <View style={styles.statusDot} />
        <Text style={styles.meta}>{match.status}</Text>
      </View>

      {selectedSelection ? (
        <View style={styles.selectionBox}>
          <Text style={styles.selectionLabel} numberOfLines={2}>
            {selectedSelection.selectionLabel}
          </Text>
          <Text style={styles.selectionOdds}>@ {selectedSelection.odds.toFixed(2)}</Text>
        </View>
      ) : (
        <View style={styles.pickPrompt}>
          <Text style={styles.pickPromptText}>{t('matchDetail.tapToSelectOdds')}</Text>
          <Ionicons name="chevron-forward" size={16} color={colors.primary} />
        </View>
      )}

      {locked && !selectedSelection && (
        <Text style={styles.lockedHint}>{t('matchDetail.unavailable')}</Text>
      )}
    </TouchableOpacity>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      padding: spacing.lg,
      marginBottom: spacing.md,
      borderWidth: 1,
      borderColor: colors.borderLight,
    },
    selectedCard: { borderColor: colors.primary, backgroundColor: colors.primary + '10' },
    submitted: { borderColor: colors.success, backgroundColor: colors.successBg },
    topRow: { flexDirection: 'row', alignItems: 'flex-start' },
    homeTeam: { fontSize: 16, fontWeight: '700', color: colors.text },
    vs: { fontSize: 11, color: colors.textLight, marginVertical: 2, fontWeight: '600' },
    awayTeam: { fontSize: 16, fontWeight: '700', color: colors.text },
    playedBadge: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      backgroundColor: colors.successBg,
      paddingHorizontal: 8,
      paddingVertical: 4,
      borderRadius: radius.full,
    },
    playedText: { fontSize: 11, fontWeight: '600', color: colors.success },
    metaRow: { flexDirection: 'row', alignItems: 'center', marginTop: spacing.sm, gap: 4 },
    meta: { fontSize: 12, color: colors.textLight },
    statusDot: { width: 3, height: 3, borderRadius: 2, backgroundColor: colors.textLight, marginHorizontal: 4 },
    selectionBox: {
      marginTop: spacing.md,
      backgroundColor: colors.background,
      borderRadius: radius.md,
      padding: spacing.md,
      borderWidth: 1,
      borderColor: colors.border,
    },
    selectionLabel: { fontSize: 13, fontWeight: '600', color: colors.text },
    selectionOdds: { fontSize: 15, fontWeight: '700', color: colors.primary, marginTop: 4 },
    pickPrompt: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      marginTop: spacing.md,
      paddingVertical: spacing.sm,
    },
    pickPromptText: { fontSize: 13, color: colors.primary, fontWeight: '600' },
    lockedHint: { marginTop: spacing.sm, fontSize: 12, color: colors.warning },
  });
}
