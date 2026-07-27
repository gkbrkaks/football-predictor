import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  RefreshControl,
  Share,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { creditService } from '../services/creditService';
import { rankingService } from '../services/rankingService';
import { leagueService } from '../services/leagueService';
import type { CouponContext, CreditStatus, League, LeagueMember, LeaderboardEntry } from '../types';
import type { LeaguesStackParamList, RootStackParamList } from '../navigation/types';

type Route = RouteProp<LeaguesStackParamList & RootStackParamList, 'LeagueDetail'>;
type Nav = NativeStackNavigationProp<RootStackParamList>;

export function LeagueDetailScreen() {
  const route = useRoute<Route>();
  const navigation = useNavigation<Nav>();
  const { leagueId } = route.params;

  const [league, setLeague] = useState<League | null>(null);
  const [members, setMembers] = useState<LeagueMember[]>([]);
  const [ranking, setRanking] = useState<LeaderboardEntry[]>([]);
  const [credits, setCredits] = useState<CreditStatus | null>(null);
  const [myRank, setMyRank] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [joining, setJoining] = useState(false);

  const load = useCallback(async () => {
    const leagueRes = await leagueService.get(leagueId);
    const leagueData = leagueRes.data;
    const membersRes = await leagueService.getMembers(leagueId);

    let rankRes;
    let meRes;
    if (leagueData.leagueType === 'GLOBAL') {
      rankRes = await rankingService.global('ALL_TIME');
      meRes = await rankingService.globalMe('ALL_TIME').catch(() => null);
      const creditRes = await creditService.getGlobal().catch(() => null);
      if (creditRes) setCredits(creditRes.data);
    } else if (leagueData.leagueType === 'PRIVATE') {
      rankRes = await rankingService.private(leagueId, 'ALL_TIME');
      meRes = await rankingService.privateMe(leagueId, 'ALL_TIME').catch(() => null);
      const creditRes = await creditService.getPrivate().catch(() => null);
      if (creditRes) setCredits(creditRes.data);
    } else {
      rankRes = await rankingService.public(leagueId, 'ALL_TIME');
      meRes = await rankingService.publicMe(leagueId, 'ALL_TIME').catch(() => null);
      const creditRes = await creditService.getPublic().catch(() => null);
      if (creditRes) setCredits(creditRes.data);
    }

    setLeague(leagueData);
    setMembers(membersRes.data);
    setRanking(rankRes.data);
    setMyRank(meRes?.data.rank ?? null);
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

  const handleJoin = async () => {
    setJoining(true);
    try {
      await leagueService.joinPublic(leagueId);
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setJoining(false);
    }
  };

  const canJoin = league?.leagueType === 'PUBLIC' && league.myRole == null;
  const isMember = league?.myRole != null || league?.leagueType === 'GLOBAL';

  const couponContext: CouponContext =
    league?.leagueType === 'PRIVATE'
      ? 'PRIVATE_LEAGUE'
      : league?.leagueType === 'PUBLIC'
        ? 'PUBLIC_LEAGUE'
        : 'GLOBAL';

  const openCoupon = () => {
    if (!league) return;
    navigation.navigate('CouponMatches', {
      context: couponContext,
      leagueId: league.id,
      leagueName: league.name,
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

          {isMember && credits && (
            <View style={styles.creditBox}>
              <Text style={styles.creditLabel}>Kredi Bakiyen</Text>
              <Text style={styles.creditValue}>{credits.credits}</Text>
              {myRank != null && <Text style={styles.creditMeta}>Sıralaman: #{myRank}</Text>}
            </View>
          )}

          {isMember && (
            <TouchableOpacity style={styles.couponBtn} onPress={openCoupon}>
              <Text style={styles.couponBtnText}>Kupon Yap</Text>
            </TouchableOpacity>
          )}

          {canJoin && (
            <TouchableOpacity style={styles.joinBtn} onPress={handleJoin} disabled={joining}>
              <Text style={styles.joinBtnText}>{joining ? 'Katılıyor...' : 'Bu Lige Katıl'}</Text>
            </TouchableOpacity>
          )}

          {(league.myRole === 'OWNER' || league.myRole === 'ADMIN') &&
            league.leagueType !== 'GLOBAL' && (
            <TouchableOpacity
              style={styles.friendInviteBtn}
              onPress={() =>
                navigation.navigate('LeagueInviteFriends', {
                  leagueId: league.id,
                  leagueName: league.name,
                })
              }
            >
              <Text style={styles.friendInviteText}>Arkadaşları Davet Et</Text>
            </TouchableOpacity>
          )}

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
  creditBox: {
    backgroundColor: colors.successBg,
    borderRadius: 10,
    padding: 14,
    marginBottom: 12,
    alignItems: 'center',
  },
  creditLabel: { color: colors.success, fontWeight: '600' },
  creditValue: { fontSize: 28, fontWeight: '700', color: colors.primary, marginTop: 4 },
  creditMeta: { color: colors.textMuted, marginTop: 4 },
  couponBtn: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    marginBottom: 16,
  },
  couponBtnText: { color: '#fff', fontWeight: '700', fontSize: 16 },
  joinBtn: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    marginBottom: 16,
  },
  joinBtnText: { color: '#fff', fontWeight: '700', fontSize: 16 },
  friendInviteBtn: {
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    marginBottom: 12,
    borderWidth: 1,
    borderColor: colors.primary,
  },
  friendInviteText: { color: colors.primary, fontWeight: '700', fontSize: 15 },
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
