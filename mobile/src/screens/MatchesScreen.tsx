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
import { MatchCard } from '../components/MatchCard';
import { demoService, type DemoStatus } from '../services/demoService';
import { matchService } from '../services/matchService';
import { predictionService } from '../services/predictionService';
import type { Match, PredictionPick } from '../types';

function extractError(e: unknown): string {
  const err = e as {
    response?: { status?: number; data?: { error?: string; message?: string } };
    message?: string;
  };
  if (err.response?.data?.error) return err.response.data.error;
  if (err.response?.status === 401) return 'Oturum geçersiz. Çıkış yapıp tekrar giriş yap.';
  if (err.response?.status === 403) return 'Giriş yapman gerekiyor.';
  if (err.message === 'Network Error') return "Backend'e bağlanılamıyor. API çalışıyor mu?";
  return err.message ?? 'Bilinmeyen hata';
}

export function MatchesScreen() {
  const [matches, setMatches] = useState<Match[]>([]);
  const [draftPicks, setDraftPicks] = useState<Record<number, PredictionPick>>({});
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);

  const canBet = !demoStatus?.enabled || demoStatus.phase === 'BETTING';

  const refreshStatus = useCallback(async () => {
    const demoRes = await demoService.status();
    setDemoStatus(demoRes.data);
    return demoRes.data;
  }, []);

  const loadMatches = useCallback(async () => {
    const status = await refreshStatus();
    if (status.enabled && status.phase !== 'BETTING') {
      setMatches([]);
      return;
    }
    const { data } = await matchService.list('SCHEDULED');
    setMatches(data);
  }, [refreshStatus]);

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

  const handleConfirm = async () => {
    if (!canBet) {
      Alert.alert('Bekle', demoStatus?.message ?? 'Şu an kupon yapılamaz.');
      return;
    }
    if (pendingCount === 0) {
      Alert.alert('Tahmin seç', 'En az bir maç için 1, X veya 2 seç.');
      return;
    }

    const predictions = Object.entries(draftPicks).map(([matchId, pick]) => ({
      matchId: Number(matchId),
      pick,
    }));

    setSubmitting(true);
    try {
      const { data } = await predictionService.submitBatch(predictions);
      setDraftPicks({});
      Alert.alert(
        'Kupon onaylandı ✓',
        `${data.submittedCount} maç oynandı.\n\nSonuçlar ~1 dk sonra gelecek.\nKuponum sekmesinden takip et.`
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
      <Text style={styles.title}>Maçlar</Text>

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
          <Text style={styles.waitText}>
            {demoStatus?.phase === 'WAITING_RESULTS'
              ? 'Sonuçlar hesaplanıyor. Kuponum sekmesine bak.'
              : 'Puanlar gösteriliyor. Kısa süre sonra yeni tur başlayacak.'}
          </Text>
        </View>
      ) : matches.length === 0 ? (
        <Text style={styles.empty}>Oynanacak maç yok. Yeni tur bekleniyor...</Text>
      ) : (
        <FlatList
          data={matches}
          keyExtractor={(m) => String(m.id)}
          contentContainerStyle={{ paddingBottom: 120 }}
          renderItem={({ item }) => (
            <MatchCard
              match={item}
              selectedPick={draftPicks[item.id] ?? item.userPick}
              onPick={(pick) => handlePick(item.id, pick)}
            />
          )}
        />
      )}

      {canBet && pendingCount > 0 && (
        <View style={styles.footer}>
          <Text style={styles.footerText}>{pendingCount} maç seçildi</Text>
          <TouchableOpacity
            style={[styles.confirmBtn, submitting && styles.confirmDisabled]}
            onPress={handleConfirm}
            disabled={submitting}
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
  title: { fontSize: 22, fontWeight: '700', marginBottom: 8 },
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
