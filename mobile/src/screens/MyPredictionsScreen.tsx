import { useCallback, useEffect, useState } from 'react';
import { ActivityIndicator, FlatList, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { demoService, type DemoStatus } from '../services/demoService';
import { predictionService } from '../services/predictionService';
import type { Prediction } from '../types';

export function MyPredictionsScreen() {
  const [predictions, setPredictions] = useState<Prediction[]>([]);
  const [demoStatus, setDemoStatus] = useState<DemoStatus | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    const [predRes, demoRes] = await Promise.all([
      predictionService.mine(),
      demoService.status(),
    ]);
    setPredictions(predRes.data);
    setDemoStatus(demoRes.data);
    setLoading(false);
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 5000);
    return () => clearInterval(interval);
  }, [load]);

  if (loading) {
    return <ActivityIndicator style={{ marginTop: 40 }} />;
  }

  return (
    <View style={styles.container}>
      <Text style={styles.title}>Oynadığım Maçlar</Text>
      {demoStatus?.enabled && (
        <View style={styles.banner}>
          <Text style={styles.bannerText}>{demoStatus.message}</Text>
        </View>
      )}
      <FlatList
        data={predictions}
        keyExtractor={(p) => String(p.id)}
        refreshControl={<RefreshControl refreshing={loading} onRefresh={load} />}
        ListEmptyComponent={<Text style={styles.empty}>Henüz onaylanmış tahmin yok.</Text>}
        renderItem={({ item }) => (
          <View style={styles.row}>
            <View style={{ flex: 1 }}>
              <Text style={styles.teams}>{item.homeTeam} vs {item.awayTeam}</Text>
              <Text style={styles.meta}>
                Tahmin: {item.pick === 'H' ? '1' : item.pick === 'D' ? 'X' : '2'}
                {item.predictedHomeScore != null && item.predictedAwayScore != null
                  ? ` · Skor: ${item.predictedHomeScore}-${item.predictedAwayScore}`
                  : ''}
                {item.scored ? ` · ${item.points} puan` : ' · Sonuç bekleniyor'}
              </Text>
            </View>
            {item.scored && (
              <Text style={[styles.badge, item.points > 0 ? styles.win : styles.loss]}>
                {item.points > 0 ? '✓' : '✗'}
              </Text>
            )}
          </View>
        )}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 16 },
  title: { fontSize: 22, fontWeight: '700', marginBottom: 4 },
  hint: { color: '#666', marginBottom: 12, fontSize: 13 },
  banner: {
    backgroundColor: '#fff3e0',
    padding: 10,
    borderRadius: 8,
    marginBottom: 12,
  },
  bannerText: { textAlign: 'center', fontWeight: '600', color: '#e65100' },
  empty: { color: '#888', marginTop: 24, textAlign: 'center' },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    padding: 14,
    marginBottom: 8,
    backgroundColor: '#f5f5f5',
    borderRadius: 8,
  },
  teams: { fontWeight: '600' },
  meta: { color: '#666', marginTop: 4 },
  badge: { fontSize: 20, fontWeight: '700', marginLeft: 8 },
  win: { color: '#2e7d32' },
  loss: { color: '#c62828' },
});
