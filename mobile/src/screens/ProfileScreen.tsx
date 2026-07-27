import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  RefreshControl,
  ScrollView,
  Share,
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
import { userService } from '../services/userService';
import { profileService } from '../services/profileService';
import type { ProfileMe, UserProfile } from '../types';
import type { RootStackParamList } from '../navigation/types';

interface Props {
  onLogout: () => void;
}

type ProfileNavigation = CompositeNavigationProp<
  BottomTabNavigationProp<{ Profile: undefined }>,
  NativeStackNavigationProp<RootStackParamList>
>;

export function ProfileScreen({ onLogout }: Props) {
  const navigation = useNavigation<ProfileNavigation>();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [social, setSocial] = useState<ProfileMe | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const [profileRes, socialRes] = await Promise.all([
        userService.getProfile(),
        profileService.getMe(),
      ]);
      setProfile(profileRes.data);
      setSocial(socialRes.data);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  if (!profile) return null;

  const earnedAchievements = profile.achievements.filter((a) => a.earned);

  const shareCode = async () => {
    if (!social?.publicUserCode) return;
    await Share.share({
      message: `Futbol Tahmin kullanıcı kodum: ${social.publicUserCode}`,
    });
  };

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
    >
      <View style={styles.avatarBox}>
        <Text style={styles.avatar}>{profile.username.charAt(0).toUpperCase()}</Text>
      </View>
      <Text style={styles.username}>{social?.displayName ?? profile.username}</Text>
      <Text style={styles.email}>{profile.email}</Text>
      <Text style={styles.memberSince}>
        Üye: {new Date(profile.memberSince).toLocaleDateString('tr-TR')}
      </Text>

      {social && (
        <View style={styles.codeCard}>
          <Text style={styles.codeLabel}>Kullanıcı kodun</Text>
          <Text style={styles.codeValue}>{social.publicUserCode}</Text>
          <TouchableOpacity style={styles.copyBtn} onPress={shareCode}>
            <Text style={styles.copyText}>Paylaş</Text>
          </TouchableOpacity>
          <Text style={styles.friendCount}>{social.friendCount} arkadaş</Text>
        </View>
      )}

      <View style={styles.socialRow}>
        <SocialButton
          label="Arkadaş ekle"
          onPress={() => navigation.navigate('AddFriend')}
        />
        <SocialButton
          label="Arkadaşlarım"
          badge={social?.friendCount}
          onPress={() => navigation.navigate('Friends')}
        />
      </View>
      <View style={styles.socialRow}>
        <SocialButton
          label="İstekler"
          badge={
            social
              ? social.incomingFriendRequestCount + social.outgoingFriendRequestCount
              : undefined
          }
          onPress={() => navigation.navigate('FriendRequests')}
        />
        <SocialButton
          label="Lig davetleri"
          badge={social?.incomingLeagueInvitationCount}
          onPress={() => navigation.navigate('IncomingLeagueInvitations')}
        />
      </View>

      <View style={styles.levelCard}>
        <Text style={styles.levelTitle}>Seviye {profile.level}</Text>
        <Text style={styles.xp}>{profile.xp} XP · {profile.totalPoints} puan</Text>
        {profile.rank != null && (
          <Text style={styles.rank}>Global sıra: #{profile.rank}</Text>
        )}
      </View>

      <Text style={styles.section}>İstatistikler</Text>
      <View style={styles.grid}>
        <StatBox label="Tahmin" value={profile.stats.totalPredictions} />
        <StatBox label="Doğru" value={profile.stats.correctPredictions} />
        <StatBox label="Tam Skor" value={profile.stats.exactScorePredictions} />
        <StatBox label="İsabet %" value={profile.stats.accuracyRate} />
        <StatBox label="Seri" value={profile.stats.currentStreak} />
        <StatBox label="En İyi Seri" value={profile.stats.bestStreak} />
      </View>

      <View style={styles.rowBetween}>
        <Text style={styles.section}>Rozetler ({profile.badges.length})</Text>
        <TouchableOpacity onPress={() => navigation.navigate('Notifications')}>
          <Text style={styles.link}>
            Bildirimler
            {social && social.unreadNotificationCount > 0
              ? ` (${social.unreadNotificationCount})`
              : ''}{' '}
            →
          </Text>
        </TouchableOpacity>
      </View>
      {profile.badges.length === 0 ? (
        <Text style={styles.muted}>Henüz rozet kazanılmadı.</Text>
      ) : (
        <View style={styles.badgeRow}>
          {profile.badges.map((b) => (
            <View key={b.id} style={styles.badge}>
              <Text style={styles.badgeIcon}>🏅</Text>
              <Text style={styles.badgeName}>{b.name}</Text>
            </View>
          ))}
        </View>
      )}

      <Text style={styles.section}>
        Başarımlar ({earnedAchievements.length}/{profile.achievements.length})
      </Text>
      {profile.achievements.map((a) => (
        <View key={a.id} style={[styles.achievement, !a.earned && styles.achievementLocked]}>
          <Text style={styles.achievementIcon}>{a.earned ? '✓' : '○'}</Text>
          <View style={{ flex: 1 }}>
            <Text style={[styles.achievementName, !a.earned && styles.muted]}>{a.name}</Text>
            <Text style={styles.achievementDesc}>{a.description}</Text>
            {a.earned && a.earnedAt && (
              <Text style={styles.earnedAt}>
                {new Date(a.earnedAt).toLocaleDateString('tr-TR')}
              </Text>
            )}
          </View>
          <Text style={styles.xpReward}>+{a.xpReward} XP</Text>
        </View>
      ))}

      <TouchableOpacity style={styles.logoutBtn} onPress={onLogout}>
        <Text style={styles.logoutText}>Çıkış Yap</Text>
      </TouchableOpacity>
    </ScrollView>
  );
}

function StatBox({ label, value }: { label: string; value: number }) {
  return (
    <View style={styles.statBox}>
      <Text style={styles.statValue}>{value}</Text>
      <Text style={styles.statLabel}>{label}</Text>
    </View>
  );
}

function SocialButton({
  label,
  badge,
  onPress,
}: {
  label: string;
  badge?: number;
  onPress: () => void;
}) {
  return (
    <TouchableOpacity style={styles.socialBtn} onPress={onPress}>
      <Text style={styles.socialBtnText}>{label}</Text>
      {badge != null && badge > 0 && (
        <View style={styles.badge}>
          <Text style={styles.badgeText}>{badge > 99 ? '99+' : badge}</Text>
        </View>
      )}
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, paddingBottom: 40 },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  avatarBox: {
    width: 72,
    height: 72,
    borderRadius: 36,
    backgroundColor: colors.primary,
    alignSelf: 'center',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 12,
  },
  avatar: { color: '#fff', fontSize: 28, fontWeight: '700' },
  username: { fontSize: 22, fontWeight: '700', textAlign: 'center' },
  email: { color: colors.textMuted, textAlign: 'center', marginTop: 4 },
  memberSince: { color: colors.textLight, textAlign: 'center', fontSize: 12, marginTop: 4 },
  codeCard: {
    marginTop: 16,
    backgroundColor: colors.card,
    borderRadius: 12,
    padding: 16,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
  },
  codeLabel: { fontSize: 12, color: colors.textMuted, fontWeight: '600' },
  codeValue: { fontSize: 22, fontWeight: '800', letterSpacing: 1, marginTop: 6, color: colors.primary },
  copyBtn: {
    marginTop: 10,
    paddingHorizontal: 20,
    paddingVertical: 8,
    backgroundColor: colors.primary,
    borderRadius: 8,
  },
  copyText: { color: '#fff', fontWeight: '700' },
  friendCount: { marginTop: 8, color: colors.textMuted, fontSize: 13 },
  socialRow: { flexDirection: 'row', gap: 8, marginTop: 12 },
  socialBtn: {
    flex: 1,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
    position: 'relative',
  },
  socialBtnText: { fontWeight: '700', color: colors.primary },
  badge: {
    position: 'absolute',
    top: -6,
    right: -6,
    backgroundColor: colors.danger,
    borderRadius: 10,
    minWidth: 20,
    height: 20,
    alignItems: 'center',
    justifyContent: 'center',
    paddingHorizontal: 4,
  },
  badgeText: { color: '#fff', fontSize: 11, fontWeight: '700' },
  levelCard: {
    backgroundColor: colors.primary,
    borderRadius: 12,
    padding: 16,
    marginTop: 16,
    marginBottom: 8,
  },
  levelTitle: { color: '#fff', fontSize: 18, fontWeight: '700' },
  xp: { color: 'rgba(255,255,255,0.85)', marginTop: 4 },
  rank: { color: colors.gold, marginTop: 6, fontWeight: '600' },
  section: { fontSize: 17, fontWeight: '700', marginTop: 20, marginBottom: 10 },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 },
  statBox: {
    width: '30%',
    flexGrow: 1,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 12,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  statValue: { fontSize: 18, fontWeight: '700', color: colors.primary },
  statLabel: { fontSize: 11, color: colors.textMuted, marginTop: 4 },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  link: { color: colors.primary, fontWeight: '600' },
  muted: { color: colors.textMuted },
  badgeRow: { flexDirection: 'row', flexWrap: 'wrap', gap: 10 },
  badge: {
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 12,
    alignItems: 'center',
    minWidth: 80,
    borderWidth: 1,
    borderColor: colors.border,
  },
  badgeIcon: { fontSize: 24 },
  badgeName: { fontSize: 11, marginTop: 4, textAlign: 'center', fontWeight: '600' },
  achievement: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 12,
    marginBottom: 8,
    borderWidth: 1,
    borderColor: colors.border,
    gap: 10,
  },
  achievementLocked: { opacity: 0.55 },
  achievementIcon: { fontSize: 18, fontWeight: '700', color: colors.primary, width: 24 },
  achievementName: { fontWeight: '600' },
  achievementDesc: { fontSize: 12, color: colors.textMuted, marginTop: 2 },
  earnedAt: { fontSize: 11, color: colors.success, marginTop: 4 },
  xpReward: { fontSize: 12, fontWeight: '700', color: colors.gold },
  logoutBtn: {
    marginTop: 28,
    backgroundColor: colors.danger,
    borderRadius: 10,
    padding: 16,
    alignItems: 'center',
  },
  logoutText: { color: '#fff', fontWeight: '700', fontSize: 16 },
});
