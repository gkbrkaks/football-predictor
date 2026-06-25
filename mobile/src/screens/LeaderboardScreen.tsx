import { useCallback, useEffect, useState } from 'react';
import { FlatList, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { leaderboardService } from '../services/leaderboardService';
import type { LeaderboardEntry } from '../types';

export function LeaderboardScreen() {
  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);

  const load = useCallback(() => {
    leaderboardService.list().then(({ data }) => setEntries(data));
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 5000);
    return () => clearInterval(interval);
  }, [load]);

  return (
    <View style={styles.container}>
      <Text style={styles.title}>Sıralama</Text>
      <FlatList
        data={entries}
        keyExtractor={(e) => String(e.userId)}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
        renderItem={({ item }) => (
          <View style={styles.row}>
            <Text style={styles.rank}>#{item.rank}</Text>
            <Text style={styles.name}>{item.username}</Text>
            <Text style={styles.points}>{item.totalPoints} puan</Text>
          </View>
        )}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 16 },
  title: { fontSize: 22, fontWeight: '700', marginBottom: 12 },
  row: { flexDirection: 'row', padding: 12, borderBottomWidth: 1, borderColor: '#eee' },
  rank: { width: 40, fontWeight: '700' },
  name: { flex: 1 },
  points: { fontWeight: '600' },
});
