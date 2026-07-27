import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation, useRoute } from '@react-navigation/native';
import type { RouteProp } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { FriendProfile } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function FriendProfileScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const route = useRoute<RouteProp<RootStackParamList, 'FriendProfile'>>();
  const { userId } = route.params;
  const [profile, setProfile] = useState<FriendProfile | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const { data } = await friendService.getProfile(userId);
      setProfile(data);
    } catch (e) {
      Alert.alert('Hata', extractError(e), [{ text: 'Tamam', onPress: () => navigation.goBack() }]);
    } finally {
      setLoading(false);
    }
  }, [navigation, userId]);

  useEffect(() => {
    load();
  }, [load]);

  const sendRequest = async () => {
    try {
      await friendService.sendRequest({ userId });
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    }
  };

  const removeFriend = () => {
    Alert.alert('Arkadaşlıktan çık', 'Emin misin?', [
      { text: 'Vazgeç', style: 'cancel' },
      {
        text: 'Çıkar',
        style: 'destructive',
        onPress: async () => {
          try {
            await friendService.removeFriend(userId);
            await load();
          } catch (e) {
            Alert.alert('Hata', extractError(e));
          }
        },
      },
    ]);
  };

  if (loading || !profile) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
    >
      <View style={styles.avatar}>
        <Text style={styles.avatarText}>{profile.username.charAt(0).toUpperCase()}</Text>
      </View>
      <Text style={styles.name}>{profile.displayName ?? profile.username}</Text>
      <Text style={styles.code}>{profile.publicUserCode}</Text>
      {profile.globalRank != null && (
        <Text style={styles.rank}>Global sıra: #{profile.globalRank}</Text>
      )}
      <Text style={styles.points}>{profile.totalPoints} puan · {profile.friendCount} arkadaş</Text>

      <View style={styles.actions}>
        {profile.friend ? (
          <>
            <TouchableOpacity
              style={styles.primaryBtn}
              onPress={() =>
                navigation.navigate('LeagueInviteFriends', { preselectedFriendId: userId })
              }
            >
              <Text style={styles.primaryText}>Lige davet et</Text>
            </TouchableOpacity>
            <TouchableOpacity style={styles.secondaryBtn} onPress={removeFriend}>
              <Text style={styles.dangerText}>Arkadaşlıktan çık</Text>
            </TouchableOpacity>
          </>
        ) : profile.pendingOutgoing ? (
          <Text style={styles.status}>İstek gönderildi</Text>
        ) : profile.pendingIncoming ? (
          <Text style={styles.status}>Gelen istek var — İstekler ekranından yanıtla</Text>
        ) : !profile.blocked ? (
          <TouchableOpacity style={styles.primaryBtn} onPress={sendRequest}>
            <Text style={styles.primaryText}>Arkadaş ekle</Text>
          </TouchableOpacity>
        ) : (
          <Text style={styles.muted}>Engellenmiş kullanıcı</Text>
        )}
      </View>

      {profile.sharedLeagues.length > 0 && (
        <>
          <Text style={styles.section}>Ortak ligler</Text>
          {profile.sharedLeagues.map((l) => (
            <TouchableOpacity
              key={l.id}
              style={styles.leagueCard}
              onPress={() => navigation.navigate('LeagueDetail', { leagueId: l.id })}
            >
              <Text style={styles.leagueName}>{l.name}</Text>
              <Text style={styles.leagueMeta}>
                {l.leagueType === 'PRIVATE' ? 'Özel' : 'Açık'} · {l.memberCount} üye
              </Text>
            </TouchableOpacity>
          ))}
        </>
      )}

      {profile.friendsSince && (
        <Text style={styles.since}>
          Arkadaş: {new Date(profile.friendsSince).toLocaleDateString('tr-TR')}
        </Text>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, paddingBottom: 40, alignItems: 'center' },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  avatar: {
    width: 80,
    height: 80,
    borderRadius: 40,
    backgroundColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 12,
  },
  avatarText: { color: '#fff', fontSize: 32, fontWeight: '700' },
  name: { fontSize: 22, fontWeight: '700' },
  code: { color: colors.textMuted, marginTop: 4 },
  rank: { color: colors.gold, fontWeight: '600', marginTop: 8 },
  points: { color: colors.textMuted, marginTop: 4 },
  actions: { width: '100%', marginTop: 20, gap: 10 },
  primaryBtn: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
  },
  primaryText: { color: '#fff', fontWeight: '700' },
  secondaryBtn: {
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  dangerText: { color: colors.danger, fontWeight: '600' },
  status: { textAlign: 'center', color: colors.textMuted },
  muted: { color: colors.textMuted },
  section: { alignSelf: 'flex-start', fontSize: 17, fontWeight: '700', marginTop: 24, marginBottom: 10 },
  leagueCard: {
    width: '100%',
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    marginBottom: 8,
    borderWidth: 1,
    borderColor: colors.border,
  },
  leagueName: { fontWeight: '700' },
  leagueMeta: { color: colors.textMuted, fontSize: 12, marginTop: 4 },
  since: { marginTop: 20, color: colors.textLight, fontSize: 12 },
});
