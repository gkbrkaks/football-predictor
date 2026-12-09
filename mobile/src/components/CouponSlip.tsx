import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import type { CouponDraftEntry } from '../stores/couponDraft';

interface Props {
  selections: CouponDraftEntry[];
  totalOdds: number;
  potentialPoints: number;
  parsedStake: number;
  stakeValid: boolean;
  onRemove: (matchId: number) => void;
  onConfirm?: () => void;
  submitting?: boolean;
  confirmDisabled?: boolean;
  compact?: boolean;
  highlightMatchId?: number;
}

export function CouponSlip({
  selections,
  totalOdds,
  potentialPoints,
  parsedStake,
  stakeValid,
  onRemove,
  onConfirm,
  submitting = false,
  confirmDisabled = false,
  compact = false,
  highlightMatchId,
}: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);

  if (selections.length === 0) {
    return null;
  }

  return (
    <View style={[styles.container, compact && styles.compact]}>
      <View style={styles.header}>
        <Text style={styles.title}>{t('matches.yourCoupon')}</Text>
        <Text style={styles.count}>{t('predictions.matchesCount', { count: selections.length })}</Text>
      </View>

      <ScrollView
        style={styles.list}
        nestedScrollEnabled
        showsVerticalScrollIndicator={false}
      >
        {selections.map((entry) => {
          const highlighted = entry.matchId === highlightMatchId;
          return (
            <View
              key={entry.matchId}
              style={[styles.item, highlighted && styles.itemHighlighted]}
            >
              <View style={styles.itemBody}>
                <Text style={styles.matchTeams} numberOfLines={1}>
                  {entry.homeTeam} — {entry.awayTeam}
                </Text>
                <Text style={styles.selectionLabel} numberOfLines={2}>
                  {entry.selectionLabel}
                </Text>
                <Text style={styles.odds}>@ {entry.odds.toFixed(2)}</Text>
              </View>
              <TouchableOpacity
                style={styles.removeBtn}
                onPress={() => onRemove(entry.matchId)}
                hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
              >
                <Ionicons name="close-circle" size={22} color={colors.danger} />
              </TouchableOpacity>
            </View>
          );
        })}
      </ScrollView>

      <View style={styles.summary}>
        <Text style={styles.summaryText}>
          {stakeValid
            ? t('matches.matchesOddsCredits', {
                count: selections.length,
                stake: parsedStake,
                odds: totalOdds.toFixed(2),
                points: potentialPoints,
              })
            : `${t('predictions.matchesCount', { count: selections.length })} · ${t('matches.enterCredits')}`}
        </Text>
      </View>

      {onConfirm && (
        <TouchableOpacity
          style={[styles.confirmBtn, (submitting || confirmDisabled || !stakeValid) && styles.confirmDisabled]}
          onPress={onConfirm}
          disabled={submitting || confirmDisabled || !stakeValid}
        >
          <Text style={styles.confirmText}>
            {submitting ? t('common.sending') : t('matches.confirmCoupon')}
          </Text>
        </TouchableOpacity>
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: {
      backgroundColor: colors.surface,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      padding: spacing.md,
      gap: spacing.sm,
    },
    compact: {
      marginBottom: spacing.sm,
    },
    header: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
    },
    title: { fontSize: 15, fontWeight: '700', color: colors.text },
    count: { fontSize: 12, fontWeight: '600', color: colors.textMuted },
    list: { maxHeight: 180 },
    item: {
      flexDirection: 'row',
      alignItems: 'flex-start',
      gap: spacing.sm,
      paddingVertical: spacing.sm,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
    },
    itemHighlighted: {
      backgroundColor: colors.primaryMuted,
      marginHorizontal: -spacing.sm,
      paddingHorizontal: spacing.sm,
      borderRadius: radius.md,
    },
    itemBody: { flex: 1 },
    matchTeams: { fontSize: 13, fontWeight: '700', color: colors.text },
    selectionLabel: { fontSize: 12, color: colors.textSecondary, marginTop: 2 },
    odds: { fontSize: 13, fontWeight: '700', color: colors.primary, marginTop: 2 },
    removeBtn: { paddingTop: 2 },
    summary: { paddingTop: spacing.xs },
    summaryText: { fontSize: 12, color: colors.textSecondary, fontWeight: '600', textAlign: 'center' },
    confirmBtn: {
      backgroundColor: colors.primary,
      padding: spacing.md,
      borderRadius: radius.md,
      alignItems: 'center',
    },
    confirmDisabled: { opacity: 0.5 },
    confirmText: { color: colors.textInverse, fontWeight: '700', fontSize: 15 },
  });
}
