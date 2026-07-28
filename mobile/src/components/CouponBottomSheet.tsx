import { useMemo, useState } from 'react';
import {
  Modal,
  SafeAreaView,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation } from '../i18n';
import { radius, shadows, spacing, useTheme } from '../theme';
import type { CouponDraftEntry } from '../stores/couponDraft';
import type { CreditStatus } from '../types';

interface Props {
  selections: CouponDraftEntry[];
  credits: CreditStatus | null;
  stake: string;
  totalOdds: number;
  potentialPoints: number;
  parsedStake: number;
  stakeValid: boolean;
  submitting: boolean;
  onStakeChange: (value: string) => void;
  onRemove: (matchId: number) => void;
  onConfirm: () => void;
}

export function CouponBottomSheet({
  selections,
  credits,
  stake,
  totalOdds,
  potentialPoints,
  parsedStake,
  stakeValid,
  submitting,
  onStakeChange,
  onRemove,
  onConfirm,
}: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [expanded, setExpanded] = useState(true);

  if (selections.length === 0) {
    return null;
  }

  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;

  return (
    <>
      {!expanded && (
        <View style={styles.collapsedWrap}>
          <TouchableOpacity style={styles.collapsedBtn} onPress={() => setExpanded(true)}>
            <Text style={styles.collapsedCount}>
              {t('predictions.matchesCount', { count: selections.length })}
            </Text>
            <Text style={styles.collapsedOdds}>{totalOdds.toFixed(2)}</Text>
          </TouchableOpacity>
        </View>
      )}

      <Modal
        visible={expanded}
        animationType="slide"
        presentationStyle="fullScreen"
        onRequestClose={() => setExpanded(false)}
      >
        <SafeAreaView style={styles.fullScreen}>
          <View style={styles.sheetHeader}>
            <View>
              <Text style={styles.sheetTitle}>{t('matches.yourCoupon')}</Text>
              <Text style={styles.sheetSub}>
                {t('predictions.matchesCount', { count: selections.length })}
                {credits != null && ` · ${t('matches.balance')}: ${credits.credits}`}
              </Text>
            </View>
            <TouchableOpacity
              onPress={() => setExpanded(false)}
              hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
            >
              <Ionicons name="chevron-down" size={22} color={colors.textMuted} />
            </TouchableOpacity>
          </View>

          <ScrollView style={styles.list} showsVerticalScrollIndicator={false}>
            {selections.map((entry) => (
              <View key={entry.matchId} style={styles.item}>
                <View style={styles.itemMain}>
                  <Text style={styles.itemTeams} numberOfLines={1}>
                    {entry.homeTeam} - {entry.awayTeam}
                  </Text>
                  <View style={styles.itemPickRow}>
                    <View style={styles.pickBadge}>
                      <Text style={styles.pickBadgeText}>{entry.selectionLabel}</Text>
                      <Text style={styles.pickOdds}>{entry.odds.toFixed(2)}</Text>
                    </View>
                  </View>
                </View>
                <TouchableOpacity onPress={() => onRemove(entry.matchId)} style={styles.removeBtn}>
                  <Ionicons name="trash-outline" size={20} color={colors.danger} />
                </TouchableOpacity>
              </View>
            ))}
          </ScrollView>

          <View style={styles.summaryGrid}>
            <View style={styles.summaryCol}>
              <Text style={styles.summaryLabel}>{t('matches.slipCost')}</Text>
              <Text style={styles.summaryValue}>
                {parsedStake || minStake} {t('common.credits')}
              </Text>
            </View>
            <View style={styles.summaryCol}>
              <Text style={styles.summaryLabel}>{t('matches.totalOdds')}</Text>
              <Text style={styles.summaryValue}>{totalOdds.toFixed(2)}</Text>
            </View>
            <View style={styles.summaryCol}>
              <Text style={styles.summaryLabel}>{t('matches.maxWin')}</Text>
              <Text style={[styles.summaryValue, styles.summaryHighlight]}>
                {stakeValid ? potentialPoints : '—'}
              </Text>
            </View>
          </View>

          <View style={styles.stakeRow}>
            <Text style={styles.stakeLabel}>{t('matches.stakeLabel')}</Text>
            <View style={styles.stakeInputRow}>
              <TouchableOpacity
                style={styles.stepBtn}
                onPress={() => onStakeChange(String(Math.max(minStake, parsedStake - 100 || minStake)))}
              >
                <Text style={styles.stepText}>-100</Text>
              </TouchableOpacity>
              <TextInput
                style={[styles.stakeInput, !stakeValid && stake !== '' && styles.stakeInvalid]}
                keyboardType="number-pad"
                value={stake}
                onChangeText={onStakeChange}
                placeholder={String(minStake)}
                placeholderTextColor={colors.textLight}
              />
              <TouchableOpacity
                style={styles.stepBtn}
                onPress={() =>
                  onStakeChange(String(Math.min(maxStake, (parsedStake || minStake) + 100)))
                }
              >
                <Text style={styles.stepText}>+100</Text>
              </TouchableOpacity>
            </View>
            {!stakeValid && stake !== '' && (
              <Text style={styles.stakeError}>
                {t('matches.creditRange', { min: minStake, max: maxStake })}
              </Text>
            )}
          </View>

          <TouchableOpacity
            style={[styles.confirmBtn, (submitting || !stakeValid) && styles.confirmDisabled]}
            onPress={onConfirm}
            disabled={submitting || !stakeValid}
          >
            <Text style={styles.confirmText}>
              {submitting ? t('common.sending') : t('matches.confirmCoupon')}
            </Text>
          </TouchableOpacity>
        </SafeAreaView>
      </Modal>
    </>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    collapsedWrap: {
      position: 'absolute',
      bottom: spacing.lg,
      left: 0,
      right: 0,
      alignItems: 'center',
    },
    collapsedBtn: {
      backgroundColor: colors.primary,
      borderRadius: radius.full,
      paddingHorizontal: spacing.xl,
      paddingVertical: spacing.md,
      flexDirection: 'row',
      gap: spacing.md,
      alignItems: 'center',
      ...shadows.md,
    },
    collapsedCount: { color: colors.textInverse, fontWeight: '700', fontSize: 15 },
    collapsedOdds: { color: 'rgba(255,255,255,0.85)', fontWeight: '800', fontSize: 16 },
    fullScreen: {
      flex: 1,
      backgroundColor: colors.surface,
      paddingHorizontal: spacing.lg,
      paddingTop: spacing.md,
      paddingBottom: spacing.lg,
    },
    sheetHeader: {
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'flex-start',
      marginBottom: spacing.md,
    },
    sheetTitle: { fontSize: 20, fontWeight: '800', color: colors.text },
    sheetSub: { fontSize: 13, color: colors.textMuted, marginTop: 2 },
    list: { flex: 1, marginBottom: spacing.md },
    item: {
      flexDirection: 'row',
      alignItems: 'flex-start',
      paddingVertical: spacing.md,
      borderBottomWidth: 1,
      borderBottomColor: colors.borderLight,
      gap: spacing.sm,
    },
    itemMain: { flex: 1 },
    itemTeams: { fontSize: 15, fontWeight: '700', color: colors.text },
    itemPickRow: { marginTop: spacing.sm },
    pickBadge: {
      flexDirection: 'row',
      alignItems: 'center',
      alignSelf: 'flex-start',
      backgroundColor: '#F5C400',
      borderRadius: radius.sm,
      paddingHorizontal: spacing.sm,
      paddingVertical: 4,
      gap: spacing.sm,
    },
    pickBadgeText: { fontSize: 13, fontWeight: '700', color: '#1a1a1a' },
    pickOdds: { fontSize: 14, fontWeight: '800', color: '#1a1a1a' },
    removeBtn: { padding: spacing.xs },
    summaryGrid: {
      flexDirection: 'row',
      gap: spacing.sm,
      marginBottom: spacing.md,
    },
    summaryCol: { flex: 1 },
    summaryLabel: { fontSize: 11, color: colors.textMuted, fontWeight: '600' },
    summaryValue: { fontSize: 14, fontWeight: '700', color: colors.text, marginTop: 2 },
    summaryHighlight: { color: colors.primary, fontSize: 16 },
    stakeRow: { marginBottom: spacing.md },
    stakeLabel: { fontSize: 13, fontWeight: '600', color: colors.text, marginBottom: spacing.sm },
    stakeInputRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    stepBtn: {
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
      paddingVertical: 10,
      paddingHorizontal: 12,
    },
    stepText: { fontWeight: '700', color: colors.primary, fontSize: 13 },
    stakeInput: {
      flex: 1,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
      paddingVertical: 10,
      textAlign: 'center',
      fontSize: 18,
      fontWeight: '700',
      color: colors.text,
    },
    stakeInvalid: { borderColor: colors.danger },
    stakeError: { color: colors.danger, fontSize: 12, marginTop: spacing.xs },
    confirmBtn: {
      backgroundColor: colors.primary,
      borderRadius: radius.md,
      paddingVertical: spacing.lg,
      alignItems: 'center',
    },
    confirmDisabled: { opacity: 0.5 },
    confirmText: { color: colors.textInverse, fontWeight: '800', fontSize: 16 },
  });
}
