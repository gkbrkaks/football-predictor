import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useRoute, type RouteProp } from '@react-navigation/native';
import { CreditStakePanel } from '../components/CreditStakePanel';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { creditService } from '../services/creditService';
import { demoService } from '../services/demoService';
import { matchService } from '../services/matchService';
import { predictionService } from '../services/predictionService';
import type { CreditStatus, Match, PredictionPick } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';

type Route = RouteProp<MatchesStackParamList & RootStackParamList, 'MatchDetail'>;

export function MatchDetailScreen() {
  const route = useRoute<Route>();
  const { matchId } = route.params;

  const [match, setMatch] = useState<Match | null>(null);
  const [pick, setPick] = useState<PredictionPick | null>(null);
  const [homeScore, setHomeScore] = useState('');
  const [awayScore, setAwayScore] = useState('');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [canBet, setCanBet] = useState(true);
  const [credits, setCredits] = useState<CreditStatus | null>(null);
  const [stake, setStake] = useState('100');

  const load = useCallback(async () => {
    const [matchRes, demoRes, creditRes] = await Promise.all([
      matchService.get(matchId),
      demoService.status().catch(() => null),
      creditService.getStatus().catch(() => null),
    ]);
    const m = matchRes.data;
    setMatch(m);
    setPick(m.userPick);
    if (creditRes) setCredits(creditRes.data);
    if (demoRes?.data.enabled) {
      setCanBet(demoRes.data.phase === 'BETTING');
    } else {
      setCanBet(!m.predictionLocked && m.status === 'SCHEDULED');
    }
    setLoading(false);
  }, [matchId]);

  useEffect(() => {
    load();
  }, [load]);

  const locked = !canBet || match?.predictionLocked || match?.submitted;
  const parsedStake = parseInt(stake, 10);
  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;
  const stakeValid =
    credits != null &&
    !Number.isNaN(parsedStake) &&
    parsedStake >= minStake &&
    parsedStake <= maxStake;

  const handleSubmit = async () => {
    if (!pick || !match) {
      Alert.alert('Eksik tahmin', '1, X veya 2 seçmelisin.');
      return;
    }
    if (!stakeValid) {
      Alert.alert(
        'Kredi hatası',
        `Kupon kredisi ${minStake} ile ${maxStake} arasında olmalı.`
      );
      return;
    }

    setSubmitting(true);
    try {
      const input: Parameters<typeof predictionService.submit>[0] = {
        matchId: match.id,
        pick,
        stakeAmount: parsedStake,
      };
      if (homeScore !== '' && awayScore !== '') {
        input.predictedHomeScore = parseInt(homeScore, 10);
        input.predictedAwayScore = parseInt(awayScore, 10);
      }
      await predictionService.submit(input);
      Alert.alert('Tahmin kaydedildi ✓', `${parsedStake} kredi ile oynandı.`);
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading || !match) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.teams}>{match.homeTeam}</Text>
      <Text style={styles.vs}>vs</Text>
      <Text style={styles.teams}>{match.awayTeam}</Text>

      <View style={styles.metaBox}>
        <Text style={styles.meta}>
          {new Date(match.kickoffAt).toLocaleString('tr-TR')}
        </Text>
        <Text style={styles.status}>{match.status}</Text>
        {match.submitted && <Text style={styles.submitted}>Tahmin yapıldı ✓</Text>}
      </View>

      {match.status === 'FINISHED' && match.homeScore != null && (
        <View style={styles.resultBox}>
          <Text style={styles.resultLabel}>Sonuç</Text>
          <Text style={styles.resultScore}>
            {match.homeScore} - {match.awayScore}
          </Text>
        </View>
      )}

      <Text style={styles.section}>Maç Sonucu (1X2)</Text>
      <Text style={styles.hint}>Doğru sonuç: 3 puan</Text>
      <View style={styles.pickRow}>
        {(['H', 'D', 'A'] as PredictionPick[]).map((p) => (
          <TouchableOpacity
            key={p}
            style={[styles.pickBtn, pick === p && styles.pickSelected, locked && styles.disabled]}
            disabled={locked}
            onPress={() => setPick(p)}
          >
            <Text style={[styles.pickText, pick === p && styles.pickTextSelected]}>
              {p === 'H' ? '1' : p === 'D' ? 'X' : '2'}
            </Text>
            <Text style={[styles.pickSub, pick === p && styles.pickTextSelected]}>
              {p === 'H' ? match.homeTeam : p === 'A' ? match.awayTeam : 'Berabere'}
            </Text>
          </TouchableOpacity>
        ))}
      </View>

      <Text style={styles.section}>Tam Skor (opsiyonel)</Text>
      <Text style={styles.hint}>Tam skor: 5 puan</Text>
      <View style={styles.scoreRow}>
        <TextInput
          style={[styles.scoreInput, locked && styles.disabled]}
          placeholder="Ev"
          keyboardType="number-pad"
          maxLength={2}
          value={homeScore}
          onChangeText={setHomeScore}
          editable={!locked}
        />
        <Text style={styles.scoreDash}>-</Text>
        <TextInput
          style={[styles.scoreInput, locked && styles.disabled]}
          placeholder="Dep"
          keyboardType="number-pad"
          maxLength={2}
          value={awayScore}
          onChangeText={setAwayScore}
          editable={!locked}
        />
      </View>

      {!locked && (
        <CreditStakePanel credits={credits} stake={stake} onStakeChange={setStake} compact />
      )}

      {!locked ? (
        <TouchableOpacity
          style={[styles.submitBtn, (submitting || !stakeValid) && styles.disabled]}
          onPress={handleSubmit}
          disabled={submitting || !stakeValid}
        >
          <Text style={styles.submitText}>
            {submitting ? 'Kaydediliyor...' : 'Tahmini Kaydet'}
          </Text>
        </TouchableOpacity>
      ) : (
        <View style={styles.lockedBox}>
          <Text style={styles.lockedText}>
            {match.submitted
              ? 'Tahmin kilitlendi. Maç başladıktan sonra değiştirilemez.'
              : 'Şu an tahmin yapılamıyor.'}
          </Text>
        </View>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 20, paddingBottom: 40 },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  teams: { fontSize: 22, fontWeight: '700', textAlign: 'center' },
  vs: { textAlign: 'center', color: colors.textMuted, marginVertical: 4 },
  metaBox: { alignItems: 'center', marginVertical: 16 },
  meta: { color: colors.textMuted },
  status: { fontWeight: '600', marginTop: 4 },
  submitted: { color: colors.success, marginTop: 4, fontWeight: '600' },
  resultBox: {
    backgroundColor: colors.successBg,
    borderRadius: 10,
    padding: 16,
    alignItems: 'center',
    marginBottom: 16,
  },
  resultLabel: { color: colors.success, fontWeight: '600' },
  resultScore: { fontSize: 28, fontWeight: '700', marginTop: 4 },
  section: { fontSize: 17, fontWeight: '700', marginTop: 16, marginBottom: 4 },
  hint: { color: colors.textMuted, fontSize: 13, marginBottom: 10 },
  pickRow: { flexDirection: 'row', gap: 8 },
  pickBtn: {
    flex: 1,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  pickSelected: { backgroundColor: colors.primary, borderColor: colors.primary },
  pickText: { fontSize: 22, fontWeight: '700' },
  pickTextSelected: { color: '#fff' },
  pickSub: { fontSize: 10, marginTop: 4, textAlign: 'center', color: colors.textMuted },
  scoreRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 12 },
  scoreInput: {
    width: 64,
    height: 56,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 10,
    textAlign: 'center',
    fontSize: 24,
    fontWeight: '700',
    backgroundColor: colors.card,
  },
  scoreDash: { fontSize: 24, fontWeight: '700', color: colors.textMuted },
  submitBtn: {
    marginTop: 24,
    backgroundColor: colors.primary,
    borderRadius: 12,
    padding: 16,
    alignItems: 'center',
  },
  submitText: { color: '#fff', fontWeight: '700', fontSize: 16 },
  disabled: { opacity: 0.5 },
  lockedBox: {
    marginTop: 24,
    backgroundColor: colors.warningBg,
    borderRadius: 10,
    padding: 16,
  },
  lockedText: { color: colors.warning, textAlign: 'center', fontWeight: '600' },
});
