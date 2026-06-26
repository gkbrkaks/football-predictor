import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { colors } from '../theme/colors';
import { authService } from '../services/authService';
import { leaderboardService } from '../services/leaderboardService';
import { leagueService } from '../services/leagueService';
import type { LeaderboardEntry, LeaderboardMe, League, PeriodType } from '../types';

const PERIODS: { key: PeriodType; label: string }[] = [
  { key: 'WEEKLY', label: 'Haftalık' },
  { key: 'MONTHLY', label: 'Aylık' },
  { key: 'ALL_TIME', label: 'Tüm Zamanlar' },
];

export function LeaderboardScreen() {
  const [entries, setEntries] = useState<LeaderboardEntry[]>([]);
  const [myRank, setMyRank] = useState<LeaderboardMe | null>(null);
  const [leagues, setLeagues] = useState<League[]>([]);
  const [selectedLeagueId, setSelectedLeagueId] = useState<number | undefined>(undefined);
  const [period, setPeriod] = useState<PeriodType>('ALL_TIME');
  const [myUserId, setMyUserId] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    const params = { leagueId: selectedLeagueId, period };
    const [listRes, meRes, leaguesRes, userRes] = await Promise.all([
      leaderboardService.list(params),
      leaderboardService.me(params).catch(() => null),
      leagueService.list().catch(() => ({ data: [] as League[] })),
      authService.me().catch(() => null),
    ]);
    setEntries(listRes.data);
    setMyRank(meRes?.data ?? null);
    setLeagues(leaguesRes.data);
    setMyUserId(userRes?.data.id ?? null);
    setLoading(false);
  }, [selectedLeagueId, period]);

  useEffect(() => {
    load();
    const interval = setInterval(load, 10000);
    return () => clearInterval(interval);
  }, [load]);

  const globalLeague = leagues.find((l) => l.leagueType === 'GLOBAL');
  const activeLeagueId = selectedLeagueId ?? globalLeague?.id;

  return (
    <View style={styles.container}>
      <View style={styles.periodRow}>
        {PERIODS.map((p) => (
          <TouchableOpacity
            key={p.key}
            style={[styles.periodBtn, period === p.key && styles.periodActive]}
            onPress={() => setPeriod(p.key)}
          >
            <Text style={[styles.periodText, period === p.key && styles.periodTextActive]}>
              {p.label}
            </Text>
          </TouchableOpacity>
        ))}
      </View>

      <FlatList
        horizontal
        data={leagues}
        keyExtractor={(l) => String(l.id)}
        showsHorizontalScrollIndicator={false}
        style={styles.leagueScroll}
        contentContainerStyle={{ gap: 8, paddingBottom: 8 }}
        renderItem={({ item }) => (
          <TouchableOpacity
            style={[
              styles.leagueChip,
              activeLeagueId === item.id && styles.leagueChipActive,
            ]}
            onPress={() => setSelectedLeagueId(item.id === globalLeague?.id ? undefined : item.id)}
          >
            <Text
              style={[
                styles.leagueChipText,
                activeLeagueId === item.id && styles.leagueChipTextActive,
              ]}
            >
              {item.leagueType === 'GLOBAL' ? '🌍 Global' : item.name}
            </Text>
          </TouchableOpacity>
        )}
      />

      {myRank && (
        <View style={styles.myRankBox}>
          <Text style={styles.myRankLabel}>Senin sıran</Text>
          <Text style={styles.myRankValue}>
            {myRank.rank != null ? `#${myRank.rank}` : '—'} · {myRank.totalPoints} puan
          </Text>
        </View>
      )}

      {loading ? (
        <ActivityIndicator style={{ marginTop: 24 }} color={colors.primary} />
      ) : (
        <FlatList
          data={entries}
          keyExtractor={(e) => `${e.userId}-${e.rank}`}
          refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
          ListEmptyComponent={<Text style={styles.empty}>Henüz sıralama yok.</Text>}
          renderItem={({ item }) => {
            const isMe = item.userId === myUserId;
            return (
              <View style={[styles.row, isMe && styles.rowMe]}>
                <Text style={[styles.rank, item.rank <= 3 && styles.rankTop]}>#{item.rank}</Text>
                <Text style={[styles.name, isMe && styles.nameMe]}>
                  {item.username}{isMe ? ' (sen)' : ''}
                </Text>
                <Text style={styles.points}>{item.totalPoints} puan</Text>
              </View>
            );
          }}
        />
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, padding: 16, backgroundColor: colors.background },
  periodRow: { flexDirection: 'row', gap: 8, marginBottom: 12 },
  periodBtn: {
    flex: 1,
    paddingVertical: 8,
    borderRadius: 8,
    backgroundColor: colors.card,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  periodActive: { backgroundColor: colors.primary, borderColor: colors.primary },
  periodText: { fontSize: 12, fontWeight: '600', color: colors.textMuted },
  periodTextActive: { color: '#fff' },
  leagueScroll: { maxHeight: 44, marginBottom: 8 },
  leagueChip: {
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 20,
    backgroundColor: colors.card,
    borderWidth: 1,
    borderColor: colors.border,
  },
  leagueChipActive: { backgroundColor: colors.successBg, borderColor: colors.primary },
  leagueChipText: { fontSize: 13, fontWeight: '600' },
  leagueChipTextActive: { color: colors.primary },
  myRankBox: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 12,
    marginBottom: 12,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  myRankLabel: { color: 'rgba(255,255,255,0.8)' },
  myRankValue: { color: '#fff', fontWeight: '700', fontSize: 16 },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 24 },
  row: {
    flexDirection: 'row',
    padding: 14,
    marginBottom: 6,
    backgroundColor: colors.card,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
  },
  rowMe: { borderColor: colors.primary, backgroundColor: colors.successBg },
  rank: { width: 40, fontWeight: '700', color: colors.textMuted },
  rankTop: { color: colors.gold },
  name: { flex: 1, fontWeight: '500' },
  nameMe: { fontWeight: '700', color: colors.primary },
  points: { fontWeight: '700' },
});
