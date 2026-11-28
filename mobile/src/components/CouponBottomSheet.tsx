import { useMemo, useState } from 'react';
import { Modal, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View } from 'react-native';
import { SafeAreaView, useSafeAreaInsets } from 'react-native-safe-area-context';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation } from '../i18n';
import { radius, shadows, spacing, useTheme } from '../theme';
import type { CouponDraftEntry } from '../stores/couponDraft';
import type { CreditStatus } from '../types';
import { displayMarketName } from '../utils/oddsLayout';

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

const QUICK_STAKES = [100, 250, 500];

/**
 * Coupon slip. Collapsed: a sticky summary bar above the tab bar, so picking several matches
 * never gets interrupted. Expanded: full slip with stake controls.
 */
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
  const insets = useSafeAreaInsets();
  const [expanded, setExpanded] = useState(false);

  if (selections.length === 0) {
    return null;
  }

  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;
  const setStakeClamped = (value: number) =>
    onStakeChange(String(Math.max(minStake, Math.min(maxStake || value, value))));

  return (
    <>
      <View style={styles.barWrap} pointerEvents="box-none">
        <TouchableOpacity style={styles.bar} onPress={() => setExpanded(true)} activeOpacity={0.9}>
          <View style={styles.barCount}>
            <Text style={styles.barCountText}>{selections.length}</Text>
          </View>
          <View style={styles.barMain}>
            <Text style={styles.barTitle}>{t('matches.yourCoupon')}</Text>
            <Text style={styles.barSub}>
              {t('matches.totalOdds')} {totalOdds.toFixed(2)}
            </Text>
          </View>
          {stakeValid && (
            <View style={styles.barWin}>
              <Text style={styles.barWinLabel}>{t('matches.maxWin')}</Text>
              <Text style={styles.barWinValue}>{potentialPoints}</Text>
            </View>
          )}
          <Ionicons name="chevron-up" size={20} color={colors.onHero} />
        </TouchableOpacity>
      </View>

      <Modal visible={expanded} animationType="slide" onRequestClose={() => setExpanded(false)}>
        <SafeAreaView style={styles.modal} edges={['top', 'bottom', 'left', 'right']}>
          <View style={[styles.sheet, { paddingBottom: Math.max(spacing.lg, insets.bottom) }]}>
            <View style={styles.sheetHeader}>
              <View style={styles.flex}>
                <Text style={styles.sheetTitle}>{t('matches.yourCoupon')}</Text>
                <Text style={styles.sheetSub}>
                  {t('predictions.matchesCount', { count: selections.length })}
                  {credits != null && ` · ${t('matches.balance')}: ${credits.credits}`}
                </Text>
              </View>
              <TouchableOpacity
                onPress={() => setExpanded(false)}
                style={styles.closeBtn}
                hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
              >
                <Ionicons name="close" size={22} color={colors.text} />
              </TouchableOpacity>
            </View>

            <ScrollView style={styles.flex} contentContainerStyle={styles.list} showsVerticalScrollIndicator={false}>
              {selections.map((entry) => (
                <View key={entry.matchId} style={styles.item}>
                  <View style={styles.flex}>
                    <Text style={styles.itemTeams} numberOfLines={1}>
                      {entry.homeTeam} – {entry.awayTeam}
                    </Text>
                    <Text style={styles.itemMarket} numberOfLines={1}>
                      {displayMarketName(entry.marketName)}
                    </Text>
                    <View style={styles.pickChip}>
                      <Text style={styles.pickChipText} numberOfLines={1}>
                        {entry.selectionLabel.split(': ').pop()}
                      </Text>
                    </View>
                  </View>
                  <Text style={styles.itemOdds}>{entry.odds.toFixed(2)}</Text>
                  <TouchableOpacity onPress={() => onRemove(entry.matchId)} style={styles.removeBtn} hitSlop={6}>
                    <Ionicons name="close-circle" size={22} color={colors.textLight} />
                  </TouchableOpacity>
                </View>
              ))}
            </ScrollView>

            <View style={styles.stakeBlock}>
              <Text style={styles.stakeLabel}>{t('matches.stakeLabel')}</Text>
              <View style={styles.stakeRow}>
                <TouchableOpacity
                  style={styles.stepBtn}
                  onPress={() => setStakeClamped((parsedStake || minStake) - 100)}
                >
                  <Ionicons name="remove" size={20} color={colors.primary} />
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
                  onPress={() => setStakeClamped((parsedStake || minStake) + 100)}
                >
                  <Ionicons name="add" size={20} color={colors.primary} />
                </TouchableOpacity>
              </View>
              <View style={styles.quickRow}>
                {[...QUICK_STAKES, maxStake].map((value, i) => {
                  const isMax = i === QUICK_STAKES.length;
                  const disabled = value < minStake || value > maxStake;
                  const active = parsedStake === value;
                  return (
                    <TouchableOpacity
                      key={isMax ? 'max' : value}
                      style={[styles.quickChip, active && styles.quickChipActive, disabled && styles.dim]}
                      disabled={disabled}
                      onPress={() => onStakeChange(String(value))}
                    >
                      <Text style={[styles.quickChipText, active && styles.quickChipTextActive]}>
                        {isMax ? 'Max' : value}
                      </Text>
                    </TouchableOpacity>
                  );
                })}
              </View>
              {!stakeValid && stake !== '' && (
                <Text style={styles.stakeError}>{t('matches.creditRange', { min: minStake, max: maxStake })}</Text>
              )}
            </View>

            <View style={styles.summary}>
              <View style={styles.summaryRow}>
                <Text style={styles.summaryLabel}>{t('matches.totalOdds')}</Text>
                <Text style={styles.summaryValue}>{totalOdds.toFixed(2)}</Text>
              </View>
              <View style={styles.summaryRow}>
                <Text style={styles.summaryLabel}>{t('matches.slipCost')}</Text>
                <Text style={styles.summaryValue}>
                  {parsedStake || minStake} {t('common.credits')}
                </Text>
              </View>
              <View style={[styles.summaryRow, styles.summaryTotal]}>
                <Text style={styles.summaryTotalLabel}>{t('matches.maxWin')}</Text>
                <Text style={styles.summaryTotalValue}>{stakeValid ? potentialPoints : '—'}</Text>
              </View>
            </View>

            <TouchableOpacity
              style={[styles.confirmBtn, (submitting || !stakeValid) && styles.dim]}
              onPress={async () => {
                await onConfirm();
              }}
              disabled={submitting || !stakeValid}
              activeOpacity={0.85}
            >
              <Ionicons name="checkmark-circle" size={20} color={colors.textInverse} />
              <Text style={styles.confirmText}>
                {submitting ? t('common.sending') : t('matches.confirmCoupon')}
              </Text>
            </TouchableOpacity>
          </View>
        </SafeAreaView>
      </Modal>
    </>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    flex: { flex: 1 },
    dim: { opacity: 0.45 },
    barWrap: {
      position: 'absolute',
      left: 0,
      right: 0,
      bottom: spacing.md,
      alignItems: 'center',
      paddingHorizontal: spacing.md,
    },
    bar: {
      width: '100%',
      maxWidth: 640,
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.hero,
      borderRadius: radius.lg,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.md,
      ...shadows.md,
    },
    barCount: {
      width: 30,
      height: 30,
      borderRadius: 15,
      backgroundColor: colors.selection,
      alignItems: 'center',
      justifyContent: 'center',
    },
    barCountText: { color: colors.onSelection, fontWeight: '800', fontSize: 14 },
    barMain: { flex: 1 },
    barTitle: { color: colors.onHero, fontWeight: '800', fontSize: 15 },
    barSub: { color: colors.onHeroMuted, fontWeight: '600', fontSize: 12, marginTop: 1 },
    barWin: { alignItems: 'flex-end' },
    barWinLabel: { color: colors.onHeroMuted, fontSize: 10, fontWeight: '700', textTransform: 'uppercase' },
    barWinValue: { color: colors.selection, fontSize: 16, fontWeight: '800' },
    modal: { flex: 1, backgroundColor: colors.background },
    sheet: {
      flex: 1,
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
      paddingHorizontal: spacing.lg,
      paddingTop: spacing.md,
      gap: spacing.md,
    },
    sheetHeader: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    sheetTitle: { fontSize: 24, fontWeight: '800', color: colors.text },
    sheetSub: { fontSize: 13, color: colors.textMuted, marginTop: 2 },
    closeBtn: {
      width: 36,
      height: 36,
      borderRadius: 18,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.borderLight,
      alignItems: 'center',
      justifyContent: 'center',
    },
    list: { gap: spacing.sm, paddingBottom: spacing.sm },
    item: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      padding: spacing.md,
    },
    itemTeams: { fontSize: 15, fontWeight: '800', color: colors.text },
    itemMarket: { fontSize: 12, fontWeight: '600', color: colors.textMuted, marginTop: 2 },
    pickChip: {
      alignSelf: 'flex-start',
      backgroundColor: colors.selection,
      borderRadius: radius.sm,
      paddingHorizontal: 8,
      paddingVertical: 3,
      marginTop: 6,
      maxWidth: '100%',
    },
    pickChipText: { fontSize: 12, fontWeight: '800', color: colors.onSelection },
    itemOdds: { fontSize: 18, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
    removeBtn: { padding: 2 },
    stakeBlock: { gap: spacing.sm },
    stakeLabel: { fontSize: 13, fontWeight: '700', color: colors.textSecondary },
    stakeRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    stepBtn: {
      width: 48,
      height: 48,
      borderRadius: radius.md,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.border,
      alignItems: 'center',
      justifyContent: 'center',
    },
    stakeInput: {
      flex: 1,
      minWidth: 0,
      width: 0, // let flex decide (web TextInput has an intrinsic width that pushed "+" off screen)
      height: 48,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
      textAlign: 'center',
      fontSize: 20,
      fontWeight: '800',
      color: colors.text,
    },
    stakeInvalid: { borderColor: colors.danger },
    quickRow: { flexDirection: 'row', gap: spacing.sm },
    quickChip: {
      flex: 1,
      paddingVertical: 8,
      borderRadius: radius.full,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.card,
      alignItems: 'center',
    },
    quickChipActive: { backgroundColor: colors.primaryMuted, borderColor: colors.primary },
    quickChipText: { fontSize: 13, fontWeight: '700', color: colors.textSecondary },
    quickChipTextActive: { color: colors.primary },
    stakeError: { color: colors.danger, fontSize: 12 },
    summary: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      paddingHorizontal: spacing.lg,
      paddingVertical: spacing.sm,
    },
    summaryRow: { flexDirection: 'row', justifyContent: 'space-between', paddingVertical: 6 },
    summaryLabel: { fontSize: 14, color: colors.textSecondary, fontWeight: '600' },
    summaryValue: { fontSize: 14, color: colors.text, fontWeight: '800' },
    summaryTotal: { borderTopWidth: 1, borderTopColor: colors.borderLight, marginTop: 4, paddingTop: 10 },
    summaryTotalLabel: { fontSize: 15, color: colors.text, fontWeight: '800' },
    summaryTotalValue: { fontSize: 20, color: colors.primary, fontWeight: '800' },
    confirmBtn: {
      flexDirection: 'row',
      gap: spacing.sm,
      backgroundColor: colors.primary,
      borderRadius: radius.lg,
      paddingVertical: spacing.lg,
      alignItems: 'center',
      justifyContent: 'center',
    },
    confirmText: { color: colors.textInverse, fontWeight: '800', fontSize: 16 },
  });
}
