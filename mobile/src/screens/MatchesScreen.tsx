import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { CreditStakePanel } from '../components/CreditStakePanel';
import { MatchCard } from '../components/MatchCard';
import { creditService } from '../services/creditService';
import { couponService } from '../services/couponService';
import { demoService, type DemoStatus } from '../services/demoService';
import { matchService } from '../services/matchService';
import type { CouponContext, CreditStatus, Match, PredictionPick } from '../types';
import type { MatchesStackParamList, RootStackParamList } from '../navigation/types';
import { extractError } from '../utils/errors';

type Route = RouteProp<MatchesStackParamList & RootStackParamList, 'MatchesList' | 'CouponMatches'>;

export function MatchesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<MatchesStackParamList>>();
  const route = useRoute<Route>();
  const params = route.params ?? {};
  const context: CouponContext = params.context ?? 'GLOBAL';
  const leagueId = params.leagueId;
  const leagueName = params.leagueName ?? 'Global Lig';

  const [matches, setMatches] = useState<Match[]>([]);
  const [draftPicks, setDraftPicks] = useState<Record<number, PredictionPick>>({});
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [credits, setCredits] = useState<CreditStatus | null>(null);
  const [stake, setStake] = useState('100');
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const canBet = !demoStatus?.enabled || demoStatus.phase === 'BETTING';

  const loadCredits = useCallback(async () => {
    try {
      let res;
      if (context === 'GLOBAL') res = await creditService.getGlobal();
      else if (context === 'PRIVATE_LEAGUE') res = await creditService.getPrivate();
      else res = await creditService.getPublic();
      setCredits(res.data);
    } catch {
      setCredits(null);
    }
  }, [context]);

  const refreshStatus = useCallback(async () => {
    const demoRes = await demoService.status();
    setDemoStatus(demoRes.data);
    return demoRes.data;
  }, []);

  const loadMatches = useCallback(async () => {
    const status = await refreshStatus();
    await loadCredits();
    if (status.enabled && status.phase !== 'BETTING') {
      setMatches([]);
      return;
    }
    const { data } = await matchService.list('SCHEDULED');
    setMatches(data);
  }, [refreshStatus, loadCredits]);

  useEffect(() => {
    loadMatches().finally(() => setLoading(false));
    const interval = setInterval(loadMatches, 5000);
    return () => clearInterval(interval);
  }, [loadMatches]);

  const handlePick = (matchId: number, pick: PredictionPick) => {
    if (!canBet) return;
    setDraftPicks((prev) => ({ ...prev, [matchId]: pick }));
  };

  const pendingCount = Object.keys(draftPicks).length;
  const parsedStake = parseInt(stake, 10);
  const minStake = credits?.minStake ?? 100;
  const maxStake = credits?.credits ?? 0;
  const stakeValid =
    credits != null &&
    !Number.isNaN(parsedStake) &&
    parsedStake >= minStake &&
    parsedStake <= maxStake;

  const contextLabel =
    context === 'GLOBAL' ? 'Global' : context === 'PRIVATE_LEAGUE' ? 'Özel Lig' : 'Açık Lig';

  const handleConfirm = async () => {
    if (!canBet) {
      Alert.alert('Bekle', demoStatus?.message ?? 'Şu an kupon yapılamaz.');
      return;
    }
    if (pendingCount === 0) {
      Alert.alert('Tahmin seç', 'En az bir maç için 1, X veya 2 seç.');
      return;
    }
    if (!stakeValid) {
      Alert.alert('Kredi hatası', `Kupon kredisi ${minStake} ile ${maxStake} arasında olmalı.`);
      return;
    }
    if (context !== 'GLOBAL' && !leagueId) {
      Alert.alert('Hata', 'Lig bilgisi eksik.');
      return;
    }

    const selections = Object.entries(draftPicks).map(([matchId, pick]) => ({
      matchId: Number(matchId),
      pick,
    }));

    setSubmitting(true);
    try {
      const request = { stakeAmount: parsedStake, selections };
      let data: import('../types').Coupon;
      if (context === 'GLOBAL') {
        ({ data } = await couponService.submitGlobal(request));
      } else if (context === 'PRIVATE_LEAGUE') {
        ({ data } = await couponService.submitPrivate(leagueId!, request));
      } else {
        ({ data } = await couponService.submitPublic(leagueId!, request));
      }

      setDraftPicks({});
      if (data.remainingCredits != null) {
        setCredits((prev) => (prev ? { ...prev, credits: data.remainingCredits! } : prev));
      }
      Alert.alert(
        'Kupon onaylandı ✓',
        `${contextLabel} · ${data.selectionsCount} maç · ${data.stakeAmount} kredi\nKalan: ${data.remainingCredits ?? '—'}`
      );
      await loadMatches();
    } catch (e: unknown) {
      Alert.alert('Kupon gönderilemedi', extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <View style={styles.container}>
      <View style={styles.contextBanner}>
        <Text style={styles.contextTitle}>{leagueName}</Text>
        <Text style={styles.contextSub}>{contextLabel} kuponu</Text>
      </View>

      {canBet && <CreditStakePanel credits={credits} stake={stake} onStakeChange={setStake} />}

      {demoStatus?.enabled && (
        <View style={[styles.banner, !canBet && styles.bannerWaiting]}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}

      {loading ? (
        <ActivityIndicator size="large" style={{ marginTop: 24 }} />
      ) : !canBet ? (
        <View style={styles.waitBox}>
          <Text style={styles.waitTitle}>Kupon dönemi kapalı</Text>
          <Text style={styles.waitText}>Sonuçlar hesaplanıyor veya yeni tur bekleniyor.</Text>
        </View>
      ) : matches.length === 0 ? (
        <Text style={styles.empty}>Oynanacak maç yok.</Text>
      ) : (
        <FlatList
          data={matches}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ paddingBottom: 140 }}
          renderItem={({ item }) => (
            <MatchCard
              match={item}
              selectedPick={draftPicks[item.id] ?? item.userPick}
              onPick={(pick) => handlePick(item.id, pick)}
              onPress={() => navigation.navigate('MatchDetail', { matchId: item.id })}
            />
          )}
        />
      )}

      {canBet && pendingCount > 0 && (
        <View style={styles.footer}>
          <Text style={styles.footerText}>
            {pendingCount} maç · {stakeValid ? `${parsedStake} kredi` : 'Kredi gir'}
          </Text>
          <TouchableOpacity
            style={[styles.confirmBtn, (submitting || !stakeValid) && styles.confirmDisabled]}
            onPress={handleConfirm}
            disabled={submitting || !stakeValid}
          >
            <Text style={styles.confirmText}>
              {submitting ? 'Gönderiliyor...' : 'Kuponu Onayla'}
            </Text>
          </TouchableOpacity>
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 16 },
  contextBanner: {
    backgroundColor: '#1a472a',
    borderRadius: 10,
    padding: 12,
    marginBottom: 12,
  },
  contextTitle: { color: '#fff', fontWeight: '700', fontSize: 16 },
  contextSub: { color: 'rgba(255,255,255,0.8)', fontSize: 12, marginTop: 2 },
  banner: {
    backgroundColor: '#e8f5e9',
    padding: 12,
    borderRadius: 8,
    marginBottom: 12,
  },
  bannerWaiting: { backgroundColor: '#fff3e0' },
  bannerText: { color: '#1a472a', fontWeight: '600', textAlign: 'center' },
  waitBox: { marginTop: 32, padding: 16, backgroundColor: '#f5f5f5', borderRadius: 8 },
  waitTitle: { fontSize: 18, fontWeight: '700', marginBottom: 8 },
  waitText: { color: '#666', lineHeight: 22 },
  empty: { color: '#888', marginTop: 24, textAlign: 'center' },
  footer: {
    position: 'absolute',
    bottom: 0,
    left: 0,
    right: 0,
    padding: 16,
    backgroundColor: '#fff',
    borderTopWidth: 1,
    borderColor: '#eee',
    gap: 8,
  },
  footerText: { textAlign: 'center', color: '#444' },
  confirmBtn: {
    backgroundColor: '#1a472a',
    padding: 16,
    borderRadius: 10,
    alignItems: 'center',
  },
  confirmDisabled: { opacity: 0.6 },
  confirmText: { color: '#fff', fontWeight: '700', fontSize: 16 },
});
