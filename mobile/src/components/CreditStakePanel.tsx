import { useEffect, useMemo, useState } from 'react';
import { StyleSheet, Text, TextInput, TouchableOpacity, View } from 'react-native';
import { radius, spacing, useTheme } from '../theme';
import type { CreditStatus } from '../types';

interface Props {
  credits: CreditStatus | null;
  stake: string;
  onStakeChange: (value: string) => void;
  compact?: boolean;
}

function formatCountdown(seconds: number) {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${m}:${s.toString().padStart(2, '0')}`;
}

export function CreditStakePanel({ credits, stake, onStakeChange, compact }: Props) {
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [countdown, setCountdown] = useState(credits?.secondsUntilRefresh ?? 0);

  useEffect(() => {
    setCountdown(credits?.secondsUntilRefresh ?? 0);
  }, [credits?.secondsUntilRefresh]);

  useEffect(() => {
    if (countdown <= 0) return;
    const timer = setInterval(() => setCountdown((c) => Math.max(0, c - 1)), 1000);
    return () => clearInterval(timer);
  }, [countdown > 0]);

  if (!credits) return null;

  const maxStake = credits.credits;
  const minStake = credits.minStake;
  const parsedStake = parseInt(stake, 10);
  const stakeValid = !Number.isNaN(parsedStake) && parsedStake >= minStake && parsedStake <= maxStake;

  const quickAmounts = [minStake, 250, 500, maxStake].filter(
    (v, i, arr) => v >= minStake && v <= maxStake && arr.indexOf(v) === i
  );

  const adjustStake = (delta: number) => {
    const current = Number.isNaN(parsedStake) ? minStake : parsedStake;
    const next = Math.min(maxStake, Math.max(minStake, current + delta));
    onStakeChange(String(next));
  };

  return (
    <View style={[styles.container, compact && styles.compact]}>
      <View style={styles.headerRow}>
        <Text style={styles.label}>Kredin</Text>
        <Text style={styles.credits}>
          {credits.credits} / {credits.maxCredits}
        </Text>
      </View>

      <View style={styles.barTrack}>
        <View
          style={[
            styles.barFill,
            { width: `${Math.max(0, Math.min(100, (credits.credits / credits.maxCredits) * 100))}%` },
          ]}
        />
      </View>

      <Text style={styles.refresh}>
        {credits.secondsUntilRefresh != null && credits.secondsUntilRefresh > 0
          ? `Sonraki bonus: ${formatCountdown(countdown)}`
          : 'Saatlik +1000 · 15 dk +100 kredi'}
      </Text>

      <Text style={styles.stakeLabel}>Kupon kredisi (min {minStake})</Text>
      <View style={styles.stakeRow}>
        <TouchableOpacity style={styles.stepBtn} onPress={() => adjustStake(-100)}>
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
        <TouchableOpacity style={styles.stepBtn} onPress={() => adjustStake(100)}>
          <Text style={styles.stepText}>+100</Text>
        </TouchableOpacity>
      </View>

      <View style={styles.quickRow}>
        {quickAmounts.map((amount) => (
          <TouchableOpacity
            key={amount}
            style={[styles.quickBtn, parsedStake === amount && styles.quickSelected]}
            onPress={() => onStakeChange(String(amount))}
          >
            <Text style={[styles.quickText, parsedStake === amount && styles.quickTextSelected]}>
              {amount === maxStake ? 'Max' : amount}
            </Text>
          </TouchableOpacity>
        ))}
      </View>

      {!stakeValid && stake !== '' && (
        <Text style={styles.error}>
          {parsedStake < minStake
            ? `En az ${minStake} kredi girmelisin`
            : `En fazla ${maxStake} kredi kullanabilirsin`}
        </Text>
      )}

      {stakeValid && (
        <Text style={styles.hint}>
          Doğru tahmin ~{(3 * parsedStake) / 100} puan · Tam skor ~{(5 * parsedStake) / 100} puan
        </Text>
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: {
      backgroundColor: colors.primaryMuted,
      borderRadius: radius.lg,
      padding: spacing.lg,
      marginBottom: spacing.md,
      borderWidth: 1,
      borderColor: colors.primarySoft,
    },
    compact: { marginBottom: spacing.lg },
    headerRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
    label: { fontWeight: '600', color: colors.primary, fontSize: 14 },
    credits: { fontWeight: '800', fontSize: 20, color: colors.primary },
    barTrack: {
      height: 8,
      backgroundColor: colors.primarySoft,
      borderRadius: radius.full,
      marginTop: spacing.sm,
      overflow: 'hidden',
    },
    barFill: { height: '100%', backgroundColor: colors.primary, borderRadius: radius.full },
    refresh: { marginTop: spacing.sm, fontSize: 12, color: colors.textSecondary },
    stakeLabel: { marginTop: spacing.md, fontWeight: '600', color: colors.text, fontSize: 14 },
    stakeRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginTop: spacing.sm },
    stepBtn: {
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
      paddingVertical: 10,
      paddingHorizontal: 12,
    },
    stepText: { fontWeight: '700', color: colors.primary, fontSize: 13 },
    stakeInput: {
      flex: 1,
      backgroundColor: colors.surface,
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
    quickRow: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
    quickBtn: {
      flex: 1,
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
      borderRadius: radius.md,
      paddingVertical: 8,
      alignItems: 'center',
    },
    quickSelected: { backgroundColor: colors.primary, borderColor: colors.primary },
    quickText: { fontWeight: '600', color: colors.textSecondary, fontSize: 13 },
    quickTextSelected: { color: colors.textInverse },
    error: { color: colors.danger, marginTop: spacing.sm, fontSize: 13 },
    hint: { color: colors.textSecondary, marginTop: spacing.sm, fontSize: 12 },
  });
}
