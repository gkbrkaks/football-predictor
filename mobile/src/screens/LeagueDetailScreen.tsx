import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  RefreshControl,
  Share,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useRoute, type RouteProp } from '@react-navigation/native';
import { colors } from '../theme/colors';
import { leaderboardService } from '../services/leaderboardService';
import { leagueService } from '../services/leagueService';
import type { League, LeagueMember, LeaderboardEntry } from '../types';
import type { LeaguesStackParamList } from '../navigation/types';

type Route = RouteProp<LeaguesStackParamList, 'LeagueDetail'>;

export function LeagueDetailScreen() {
  const route = useRoute<Route>();
  const { leagueId } = route.params;

  const [league, setLeague] = useState<League | null>(null);
  const [members, setMembers] = useState<LeagueMember[]>([]);
  const [ranking, setRanking] = useState<LeaderboardEntry[]>([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    const [leagueRes, membersRes, rankRes] = await Promise.all([
      leagueService.get(leagueId),
      leagueService.getMembers(leagueId),
      leaderboardService.list({ leagueId, period: 'ALL_TIME' }),
    ]);
    setLeague(leagueRes.data);
    setMembers(membersRes.data);
    setRanking(rankRes.data);
    setLoading(false);
  }, [leagueId]);

  useEffect(() => {
    load();
  }, [load]);

  const shareInvite = async () => {
    if (!league?.inviteCode) return;
    await Share.share({
      message: `"${league.name}" ligine katıl! Davet kodu: ${league.inviteCode}\n\nKodu uygulamada "Koda Katıl" bölümüne gir.`,
    });
  };

  if (loading || !league) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <FlatList
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
      ListHeaderComponent={
        <>
          <Text style={styles.title}>{league.name}</Text>
          {league.description ? (
            <Text style={styles.desc}>{league.description}</Text>
          ) : null}
          <Text style={styles.meta}>
            {league.memberCount} üye · {league.season} ·{' '}
            {league.leagueType === 'GLOBAL' ? 'Global' : league.leagueType === 'PUBLIC' ? 'Açık' : 'Özel'}
          </Text>

          {league.inviteCode && league.myRole === 'OWNER' && (
            <View style={styles.inviteBox}>
              <Text style={styles.inviteLabel}>Davet Kodu (QR için paylaş)</Text>
              <Text style={styles.inviteCode}>{league.inviteCode}</Text>
              <TouchableOpacity style={styles.shareBtn} onPress={shareInvite}>
                <Text style={styles.shareText}>Kodu Paylaş</Text>
              </TouchableOpacity>
            </View>
          )}

          <Text style={styles.section}>Lig Sıralaması</Text>
          {ranking.length === 0 ? (
            <Text style={styles.muted}>Henüz puan yok.</Text>
          ) : (
            ranking.slice(0, 10).map((e) => (
              <View key={e.userId} style={styles.rankRow}>
                <Text style={styles.rankNum}>#{e.rank}</Text>
                <Text style={styles.rankName}>{e.username}</Text>
                <Text style={styles.rankPts}>{e.totalPoints}p</Text>
              </View>
            ))
          )}

          <Text style={styles.section}>Üyeler</Text>
        </>
      }
      data={members}
      keyExtractor={(m) => String(m.userId)}
      renderItem={({ item }) => (
        <View style={styles.memberRow}>
          <View style={{ flex: 1 }}>
            <Text style={styles.memberName}>
              {item.username}
              {item.role === 'OWNER' ? ' 👑' : ''}
            </Text>
            <Text style={styles.memberMeta}>
              {item.totalPoints} puan
              {item.rank != null ? ` · #${item.rank}` : ''}
            </Text>
          </View>
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, paddingBottom: 32 },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  title: { fontSize: 22, fontWeight: '700' },
  desc: { color: colors.textMuted, marginTop: 6, lineHeight: 20 },
  meta: { color: colors.textLight, marginTop: 4, marginBottom: 16 },
  inviteBox: {
    backgroundColor: colors.primary,
    borderRadius: 12,
    padding: 16,
    marginBottom: 20,
    alignItems: 'center',
  },
  inviteLabel: { color: 'rgba(255,255,255,0.8)', fontSize: 13 },
  inviteCode: {
    color: '#fff',
    fontSize: 28,
    fontWeight: '700',
    letterSpacing: 4,
    marginVertical: 8,
  },
  shareBtn: {
    backgroundColor: 'rgba(255,255,255,0.2)',
    borderRadius: 8,
    paddingHorizontal: 20,
    paddingVertical: 10,
    marginTop: 4,
  },
  shareText: { color: '#fff', fontWeight: '600' },
  section: { fontSize: 17, fontWeight: '700', marginTop: 16, marginBottom: 10 },
  muted: { color: colors.textMuted, marginBottom: 8 },
  rankRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: 10,
    borderBottomWidth: 1,
    borderColor: colors.border,
  },
  rankNum: { width: 36, fontWeight: '700', color: colors.primary },
  rankName: { flex: 1 },
  rankPts: { fontWeight: '600' },
  memberRow: {
    padding: 12,
    backgroundColor: colors.card,
    borderRadius: 8,
    marginBottom: 6,
    borderWidth: 1,
    borderColor: colors.border,
  },
  memberName: { fontWeight: '600' },
  memberMeta: { color: colors.textMuted, fontSize: 12, marginTop: 2 },
});
