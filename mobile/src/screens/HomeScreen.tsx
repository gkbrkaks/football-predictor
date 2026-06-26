import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { CompositeNavigationProp } from '@react-navigation/native';
import type { BottomTabNavigationProp } from '@react-navigation/bottom-tabs';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { colors } from '../theme/colors';
import { matchService } from '../services/matchService';
import { notificationService } from '../services/notificationService';
import { seasonService } from '../services/seasonService';
import { userService } from '../services/userService';
import type { Match, UserProfile } from '../types';
import type { RootStackParamList } from '../navigation/types';

type HomeNavigation = CompositeNavigationProp<
  BottomTabNavigationProp<{ Home: undefined; MatchesTab: undefined }>,
  NativeStackNavigationProp<RootStackParamList>
>;

export function HomeScreen() {
  const navigation = useNavigation<HomeNavigation>();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [matches, setMatches] = useState<Match[]>([]);
  const [seasonName, setSeasonName] = useState('');
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const [profileRes, matchesRes, seasonRes, unreadRes] = await Promise.all([
        userService.getProfile(),
        matchService.list('SCHEDULED'),
        seasonService.getActive().catch(() => null),
        notificationService.unreadCount().catch(() => ({ data: { count: 0 } })),
      ]);
      setProfile(profileRes.data);
      setMatches(matchesRes.data.slice(0, 3));
      setSeasonName(seasonRes?.data.name ?? '');
      setUnread(unreadRes.data.count);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 15000);
    return () => clearInterval(interval);
  }, [load]);

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  const xpProgress = profile ? profile.xp % 100 : 0;

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
    >
      <View style={styles.header}>
        <View>
          <Text style={styles.greeting}>Merhaba, {profile?.username ?? '...'}</Text>
          {seasonName ? <Text style={styles.season}>{seasonName} Sezonu</Text> : null}
        </View>
        <TouchableOpacity
          style={styles.notifBtn}
          onPress={() => navigation.getParent()?.navigate('Notifications')}
        >
          <Text style={styles.notifIcon}>🔔</Text>
          {unread > 0 && (
            <View style={styles.badge}>
              <Text style={styles.badgeText}>{unread > 9 ? '9+' : unread}</Text>
            </View>
          )}
        </TouchableOpacity>
      </View>

      <View style={styles.heroCard}>
        <View style={styles.levelRow}>
          <Text style={styles.levelLabel}>Seviye {profile?.level ?? 1}</Text>
          <Text style={styles.xpText}>{profile?.xp ?? 0} XP</Text>
        </View>
        <View style={styles.xpBar}>
          <View style={[styles.xpFill, { width: `${xpProgress}%` }]} />
        </View>
        <View style={styles.pointsRow}>
          <View style={styles.pointBox}>
            <Text style={styles.pointValue}>{profile?.totalPoints ?? 0}</Text>
            <Text style={styles.pointLabel}>Puan</Text>
          </View>
          <View style={styles.divider} />
          <View style={styles.pointBox}>
            <Text style={styles.pointValue}>
              {profile?.rank != null ? `#${profile.rank}` : '—'}
            </Text>
            <Text style={styles.pointLabel}>Sıralama</Text>
          </View>
          <View style={styles.divider} />
          <View style={styles.pointBox}>
            <Text style={styles.pointValue}>{profile?.stats.accuracyRate ?? 0}%</Text>
            <Text style={styles.pointLabel}>İsabet</Text>
          </View>
        </View>
      </View>

      <View style={styles.statsRow}>
        <View style={styles.statChip}>
          <Text style={styles.statValue}>{profile?.stats.currentStreak ?? 0}</Text>
          <Text style={styles.statLabel}>Seri</Text>
        </View>
        <View style={styles.statChip}>
          <Text style={styles.statValue}>{profile?.stats.bestStreak ?? 0}</Text>
          <Text style={styles.statLabel}>En İyi</Text>
        </View>
        <View style={styles.statChip}>
          <Text style={styles.statValue}>{profile?.stats.weeklyBonuses ?? 0}</Text>
          <Text style={styles.statLabel}>Haftalık Bonus</Text>
        </View>
        <View style={styles.statChip}>
          <Text style={styles.statValue}>{profile?.badges.length ?? 0}</Text>
          <Text style={styles.statLabel}>Rozet</Text>
        </View>
      </View>

      <Text style={styles.sectionTitle}>Yaklaşan Maçlar</Text>
      {matches.length === 0 ? (
        <Text style={styles.empty}>Şu an oynanacak maç yok.</Text>
      ) : (
        matches.map((m) => (
          <TouchableOpacity
            key={m.id}
            style={styles.matchRow}
            onPress={() => navigation.getParent()?.navigate('MatchDetail', { matchId: m.id })}
          >
            <View style={{ flex: 1 }}>
              <Text style={styles.matchTeams}>{m.homeTeam} vs {m.awayTeam}</Text>
              <Text style={styles.matchMeta}>
                {new Date(m.kickoffAt).toLocaleString('tr-TR')}
                {m.submitted ? ' · Tahmin yapıldı ✓' : ''}
              </Text>
            </View>
            <Text style={styles.chevron}>›</Text>
          </TouchableOpacity>
        ))
      )}

      <TouchableOpacity
        style={styles.ctaBtn}
        onPress={() => navigation.navigate('MatchesTab')}
      >
        <Text style={styles.ctaText}>Tüm Maçlara Git →</Text>
      </TouchableOpacity>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, paddingBottom: 32 },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  header: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 16 },
  greeting: { fontSize: 22, fontWeight: '700', color: colors.text },
  season: { color: colors.textMuted, marginTop: 4 },
  notifBtn: { padding: 8, position: 'relative' },
  notifIcon: { fontSize: 22 },
  badge: {
    position: 'absolute',
    top: 4,
    right: 4,
    backgroundColor: colors.danger,
    borderRadius: 8,
    minWidth: 16,
    height: 16,
    alignItems: 'center',
    justifyContent: 'center',
  },
  badgeText: { color: '#fff', fontSize: 10, fontWeight: '700' },
  heroCard: {
    backgroundColor: colors.primary,
    borderRadius: 16,
    padding: 20,
    marginBottom: 16,
  },
  levelRow: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 8 },
  levelLabel: { color: '#fff', fontWeight: '700', fontSize: 16 },
  xpText: { color: 'rgba(255,255,255,0.8)', fontSize: 13 },
  xpBar: { height: 6, backgroundColor: 'rgba(255,255,255,0.3)', borderRadius: 3, marginBottom: 16 },
  xpFill: { height: 6, backgroundColor: colors.gold, borderRadius: 3 },
  pointsRow: { flexDirection: 'row', alignItems: 'center' },
  pointBox: { flex: 1, alignItems: 'center' },
  pointValue: { color: '#fff', fontSize: 22, fontWeight: '700' },
  pointLabel: { color: 'rgba(255,255,255,0.75)', fontSize: 12, marginTop: 2 },
  divider: { width: 1, height: 36, backgroundColor: 'rgba(255,255,255,0.25)' },
  statsRow: { flexDirection: 'row', gap: 8, marginBottom: 20 },
  statChip: {
    flex: 1,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 10,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  statValue: { fontWeight: '700', fontSize: 16, color: colors.primary },
  statLabel: { fontSize: 10, color: colors.textMuted, marginTop: 2, textAlign: 'center' },
  sectionTitle: { fontSize: 18, fontWeight: '700', marginBottom: 10 },
  empty: { color: colors.textMuted, marginBottom: 12 },
  matchRow: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    padding: 14,
    borderRadius: 10,
    marginBottom: 8,
    borderWidth: 1,
    borderColor: colors.border,
  },
  matchTeams: { fontWeight: '600', fontSize: 15 },
  matchMeta: { color: colors.textMuted, fontSize: 12, marginTop: 4 },
  chevron: { fontSize: 22, color: colors.textLight },
  ctaBtn: {
    marginTop: 8,
    backgroundColor: colors.card,
    borderWidth: 1,
    borderColor: colors.primary,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
  },
  ctaText: { color: colors.primary, fontWeight: '700' },
});
