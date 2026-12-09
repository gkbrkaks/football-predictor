import { useMemo, useState } from 'react';
import {
  Keyboard,
  KeyboardAvoidingView,
  Modal,
  Platform,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { SafeAreaProvider, useSafeAreaInsets } from 'react-native-safe-area-context';
import { useFloatingBottomInset } from '../hooks/useFloatingBottomInset';
import Ionicons from '@expo/vector-icons/Ionicons';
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
  onClear?: () => void;
  onConfirm: () => void;
  /** League the coupon is played in, shown in the slip header. */
  areaName?: string;
}

const QUICK_STAKES = [100, 250, 500];
const IS_IOS = Platform.OS === 'ios';

/**
 * Coupon slip. Collapsed: a sticky summary bar, so picking several matches is never interrupted.
 * Expanded: iOS page sheet (stays clear of the notch / Dynamic Island, swipe down to close) or a
 * safe-area aware full screen on Android, with totals and the confirm button pinned to the bottom.
 */
export function CouponBottomSheet(props: Props) {
  const { selections, totalOdds, potentialPoints, stakeValid } = props;
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [expanded, setExpanded] = useState(false);
  const bottomInset = useFloatingBottomInset();

  if (selections.length === 0) {
    return null;
  }

  return (
    <>
      <View style={[styles.barWrap, { bottom: spacing.md + bottomInset }]} pointerEvents="box-none">
        <TouchableOpacity style={styles.bar} onPress={() => setExpanded(true)} activeOpacity={0.9}>
          <View style={styles.barCount}>
            <Text style={styles.barCountText}>{selections.length}</Text>
          </View>
          <View style={styles.flex}>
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

      <Modal
        visible={expanded}
        animationType="slide"
        presentationStyle={IS_IOS ? 'pageSheet' : 'fullScreen'}
        statusBarTranslucent={!IS_IOS}
        onRequestClose={() => setExpanded(false)}
      >
        {/* A Modal is a separate native root: it needs its own provider to know the safe area. */}
        <SafeAreaProvider>
          <CouponSheet {...props} onClose={() => setExpanded(false)} />
        </SafeAreaProvider>
      </Modal>
    </>
  );
}

function CouponSheet({
  areaName,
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
  onClear,
  onConfirm,
  onClose,
}: Props & { onClose: () => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const insets = useSafeAreaInsets();

  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;
  const setStake = (value: number) => {
    Keyboard.dismiss();
    onStakeChange(String(Math.max(minStake, Math.min(maxStake || value, value))));
  };

  return (
    <View style={[styles.sheetRoot, { paddingTop: IS_IOS ? 0 : insets.top }]}>
      {IS_IOS && <View style={styles.grabber} />}

      <View style={styles.header}>
        <View style={styles.flex}>
          <Text style={styles.title}>{t('matches.yourCoupon')}</Text>
          {!!areaName && (
            <View style={styles.areaRow}>
              <Ionicons name="trophy" size={12} color={colors.primary} />
              <Text style={styles.areaText} numberOfLines={1}>{areaName}</Text>
            </View>
          )}
          <Text style={styles.subtitle}>
            {t('predictions.matchesCount', { count: selections.length })}
            {credits != null && ` · ${t('matches.balance')}: ${credits.credits}`}
          </Text>
        </View>
        {onClear && (
          <TouchableOpacity onPress={onClear} style={styles.clearBtn} hitSlop={8}>
            <Ionicons name="trash-outline" size={15} color={colors.danger} />
            <Text style={styles.clearText}>{t('matches.clearCoupon')}</Text>
          </TouchableOpacity>
        )}
        <TouchableOpacity
          onPress={onClose}
          style={styles.closeBtn}
          hitSlop={10}
          accessibilityRole="button"
          accessibilityLabel={t('matches.closeCoupon')}
        >
          <Ionicons name="close" size={22} color={colors.text} />
        </TouchableOpacity>
      </View>

      <KeyboardAvoidingView style={styles.flex} behavior={IS_IOS ? 'padding' : undefined}>
        <ScrollView
          style={styles.flex}
          contentContainerStyle={styles.scroll}
          keyboardShouldPersistTaps="handled"
          keyboardDismissMode="on-drag"
          showsVerticalScrollIndicator={false}
        >
          <View style={styles.list}>
            {selections.map((entry, index) => (
              <View key={entry.matchId} style={[styles.item, index > 0 && styles.itemDivider]}>
                <View style={styles.flex}>
                  <Text style={styles.itemTeams} numberOfLines={1}>
                    {entry.homeTeam} – {entry.awayTeam}
                  </Text>
                  <View style={styles.itemMeta}>
                    <Text style={styles.itemMarket} numberOfLines={1}>
                      {displayMarketName(entry.marketName)}
                    </Text>
                    <View style={styles.pickChip}>
                      <Text style={styles.pickChipText} numberOfLines={1}>
                        {entry.selectionLabel.split(': ').pop()}
                      </Text>
                    </View>
                  </View>
                </View>
                <Text style={styles.itemOdds}>{entry.odds.toFixed(2)}</Text>
                <TouchableOpacity
                  onPress={() => onRemove(entry.matchId)}
                  style={styles.removeBtn}
                  hitSlop={8}
                  accessibilityLabel={t('matches.removeFromCoupon')}
                >
                  <Ionicons name="close" size={16} color={colors.textMuted} />
                </TouchableOpacity>
              </View>
            ))}
          </View>

          <View style={styles.stakeCard}>
            <View style={styles.stakeHeader}>
              <Text style={styles.stakeLabel}>{t('matches.stakeLabel')}</Text>
              {credits != null && (
                <Text style={styles.stakeBalance}>
                  {t('matches.balance')}: {credits.credits}
                </Text>
              )}
            </View>
            <View style={styles.stakeRow}>
              <TouchableOpacity style={styles.stepBtn} onPress={() => setStake((parsedStake || minStake) - 100)}>
                <Ionicons name="remove" size={22} color={colors.primary} />
              </TouchableOpacity>
              <TextInput
                style={[styles.stakeInput, !stakeValid && stake !== '' && styles.stakeInvalid]}
                keyboardType="number-pad"
                returnKeyType="done"
                value={stake}
                onChangeText={onStakeChange}
                placeholder={String(minStake)}
                placeholderTextColor={colors.textLight}
                selectTextOnFocus
              />
              <TouchableOpacity style={styles.stepBtn} onPress={() => setStake((parsedStake || minStake) + 100)}>
                <Ionicons name="add" size={22} color={colors.primary} />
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
                    onPress={() => setStake(value)}
                  >
                    <Text style={[styles.quickChipText, active && styles.quickChipTextActive]}>
                      {isMax ? t('matches.maxStake') : value}
                    </Text>
                  </TouchableOpacity>
                );
              })}
            </View>
            {!stakeValid && stake !== '' && (
              <Text style={styles.stakeError}>{t('matches.creditRange', { min: minStake, max: maxStake })}</Text>
            )}
          </View>
        </ScrollView>

        <View style={[styles.footer, { paddingBottom: Math.max(insets.bottom, spacing.md) + spacing.sm }]}>
          <View style={styles.totals}>
            <View>
              <Text style={styles.totalLabel}>{t('matches.totalOdds')}</Text>
              <Text style={styles.totalValue}>{totalOdds.toFixed(2)}</Text>
            </View>
            <View style={styles.totalRight}>
              <Text style={styles.totalLabel}>{t('matches.maxWin')}</Text>
              <Text style={styles.winValue}>{stakeValid ? potentialPoints : '—'}</Text>
            </View>
          </View>
          <TouchableOpacity
            style={[styles.confirmBtn, (submitting || !stakeValid) && styles.dim]}
            onPress={() => {
              Keyboard.dismiss();
              onConfirm();
            }}
            disabled={submitting || !stakeValid}
            activeOpacity={0.85}
          >
            <Ionicons name="checkmark-circle" size={20} color={colors.textInverse} />
            <Text style={styles.confirmText}>
              {submitting
                ? t('common.sending')
                : `${t('matches.confirmCoupon')} · ${parsedStake || minStake} ${t('common.credits')}`}
            </Text>
          </TouchableOpacity>
        </View>
      </KeyboardAvoidingView>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    flex: { flex: 1 },
    dim: { opacity: 0.45 },
    // ---- collapsed bar ----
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
    barTitle: { color: colors.onHero, fontWeight: '800', fontSize: 15 },
    barSub: { color: colors.onHeroMuted, fontWeight: '600', fontSize: 12, marginTop: 1 },
    barWin: { alignItems: 'flex-end' },
    barWinLabel: { color: colors.onHeroMuted, fontSize: 10, fontWeight: '700', textTransform: 'uppercase' },
    barWinValue: { color: colors.selection, fontSize: 16, fontWeight: '800' },
    // ---- sheet ----
    sheetRoot: { flex: 1, backgroundColor: colors.background },
    grabber: {
      alignSelf: 'center',
      width: 40,
      height: 5,
      borderRadius: 3,
      backgroundColor: colors.border,
      marginTop: spacing.sm,
    },
    header: {
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.sm,
      paddingHorizontal: spacing.lg,
      paddingTop: spacing.md,
      paddingBottom: spacing.md,
    },
    title: { fontSize: 24, fontWeight: '800', color: colors.text },
    areaRow: { flexDirection: 'row', alignItems: 'center', gap: 4, marginTop: 2 },
    areaText: { fontSize: 13, fontWeight: '800', color: colors.primary, flexShrink: 1 },
    subtitle: { fontSize: 13, color: colors.textMuted, marginTop: 2, fontWeight: '600' },
    clearBtn: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      paddingHorizontal: 10,
      paddingVertical: 7,
      borderRadius: radius.full,
      backgroundColor: colors.dangerSoft,
    },
    clearText: { fontSize: 12, fontWeight: '700', color: colors.danger },
    closeBtn: {
      width: 40,
      height: 40,
      borderRadius: 20,
      backgroundColor: colors.card,
      borderWidth: 1,
      borderColor: colors.borderLight,
      alignItems: 'center',
      justifyContent: 'center',
    },
    scroll: {
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
      paddingHorizontal: spacing.lg,
      paddingBottom: spacing.lg,
      gap: spacing.md,
    },
    list: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      paddingHorizontal: spacing.md,
    },
    item: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, paddingVertical: spacing.md },
    itemDivider: { borderTopWidth: 1, borderTopColor: colors.borderLight },
    itemTeams: { fontSize: 15, fontWeight: '800', color: colors.text },
    itemMeta: { flexDirection: 'row', alignItems: 'center', gap: 6, marginTop: 4 },
    itemMarket: { fontSize: 12, fontWeight: '600', color: colors.textMuted, flexShrink: 1 },
    pickChip: {
      backgroundColor: colors.selection,
      borderRadius: 6,
      paddingHorizontal: 7,
      paddingVertical: 2,
    },
    pickChipText: { fontSize: 12, fontWeight: '800', color: colors.onSelection },
    itemOdds: { fontSize: 17, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
    removeBtn: {
      width: 28,
      height: 28,
      borderRadius: 14,
      backgroundColor: colors.background,
      alignItems: 'center',
      justifyContent: 'center',
    },
    stakeCard: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      padding: spacing.md,
      gap: spacing.sm,
    },
    stakeHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
    stakeLabel: { fontSize: 14, fontWeight: '800', color: colors.text },
    stakeBalance: { fontSize: 12, fontWeight: '600', color: colors.textMuted },
    stakeRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    stepBtn: {
      width: 50,
      height: 50,
      borderRadius: radius.md,
      backgroundColor: colors.background,
      alignItems: 'center',
      justifyContent: 'center',
    },
    stakeInput: {
      flex: 1,
      minWidth: 0,
      width: 0, // let flex decide (web TextInput has an intrinsic width)
      height: 50,
      backgroundColor: colors.background,
      borderWidth: 1,
      borderColor: 'transparent',
      borderRadius: radius.md,
      textAlign: 'center',
      fontSize: 22,
      fontWeight: '800',
      color: colors.text,
    },
    stakeInvalid: { borderColor: colors.danger },
    quickRow: { flexDirection: 'row', gap: spacing.sm },
    quickChip: {
      flex: 1,
      paddingVertical: 9,
      borderRadius: radius.full,
      borderWidth: 1,
      borderColor: colors.border,
      alignItems: 'center',
    },
    quickChipActive: { backgroundColor: colors.primary, borderColor: colors.primary },
    quickChipText: { fontSize: 13, fontWeight: '700', color: colors.textSecondary },
    quickChipTextActive: { color: colors.textInverse },
    stakeError: { color: colors.danger, fontSize: 12, fontWeight: '600' },
    footer: {
      backgroundColor: colors.surface,
      borderTopWidth: 1,
      borderTopColor: colors.borderLight,
      paddingHorizontal: spacing.lg,
      paddingTop: spacing.md,
      gap: spacing.md,
      ...shadows.md,
    },
    totals: {
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
      flexDirection: 'row',
      justifyContent: 'space-between',
      alignItems: 'flex-end',
    },
    totalRight: { alignItems: 'flex-end' },
    totalLabel: { fontSize: 11, fontWeight: '700', color: colors.textMuted, textTransform: 'uppercase', letterSpacing: 0.4 },
    totalValue: { fontSize: 20, fontWeight: '800', color: colors.text, marginTop: 2 },
    winValue: { fontSize: 24, fontWeight: '800', color: colors.primary, marginTop: 2 },
    confirmBtn: {
      width: '100%',
      maxWidth: 640,
      alignSelf: 'center',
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
