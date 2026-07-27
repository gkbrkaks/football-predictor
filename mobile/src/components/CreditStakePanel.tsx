import { useEffect, useState } from 'react';
import { StyleSheet, Text, TextInput, TouchableOpacity, View } from 'react-native';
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

const styles = StyleSheet.create({
  container: {
    backgroundColor: '#f0f7f2',
    borderRadius: 10,
    padding: 14,
    marginBottom: 12,
    borderWidth: 1,
    borderColor: '#c8e6c9',
  },
  compact: { marginBottom: 16 },
  headerRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  label: { fontWeight: '600', color: '#1a472a' },
  credits: { fontWeight: '700', fontSize: 18, color: '#1a472a' },
  barTrack: {
    height: 8,
    backgroundColor: '#dcedc8',
    borderRadius: 4,
    marginTop: 8,
    overflow: 'hidden',
  },
  barFill: { height: '100%', backgroundColor: '#1a472a', borderRadius: 4 },
  refresh: { marginTop: 6, fontSize: 12, color: '#666' },
  stakeLabel: { marginTop: 12, fontWeight: '600', color: '#333' },
  stakeRow: { flexDirection: 'row', alignItems: 'center', gap: 8, marginTop: 8 },
  stepBtn: {
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 8,
    paddingVertical: 10,
    paddingHorizontal: 12,
  },
  stepText: { fontWeight: '700', color: '#1a472a' },
  stakeInput: {
    flex: 1,
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 8,
    paddingVertical: 10,
    textAlign: 'center',
    fontSize: 18,
    fontWeight: '700',
  },
  stakeInvalid: { borderColor: '#c62828' },
  quickRow: { flexDirection: 'row', gap: 8, marginTop: 10 },
  quickBtn: {
    flex: 1,
    backgroundColor: '#fff',
    borderWidth: 1,
    borderColor: '#ccc',
    borderRadius: 8,
    paddingVertical: 8,
    alignItems: 'center',
  },
  quickSelected: { backgroundColor: '#1a472a', borderColor: '#1a472a' },
  quickText: { fontWeight: '600', color: '#333' },
  quickTextSelected: { color: '#fff' },
  error: { color: '#c62828', marginTop: 8, fontSize: 13 },
  hint: { color: '#666', marginTop: 8, fontSize: 12 },
});
