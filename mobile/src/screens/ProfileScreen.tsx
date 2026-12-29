import { useCallback, useEffect, useLayoutEffect, useMemo, useState } from 'react';
import {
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
import { radius, spacing, useTheme } from '../theme';
import { useTranslation } from '../i18n';
import { userService } from '../services/userService';
import { profileService } from '../services/profileService';
import type { ProfileMe, UserProfile } from '../types';
import type { RootStackParamList } from '../navigation/types';
import { Avatar, IconButton, LoadingScreen } from '../components/ui';
import Ionicons from '@expo/vector-icons/Ionicons';
import { PremiumBadge } from '../components/PremiumBadge';
import { MembershipCard } from '../components/MembershipCard';
import { MyStatsCard } from '../components/MyStatsCard';
import { shareApp } from '../utils/shareApp';
import { ShareAppCard } from '../components/ShareAppCard';

interface Props {
  onLogout: () => void;
}

type ProfileNavigation = CompositeNavigationProp<
  BottomTabNavigationProp<{ Profile: undefined }>,
  NativeStackNavigationProp<RootStackParamList>
>;

export function ProfileScreen({ onLogout }: Props) {
  const navigation = useNavigation<ProfileNavigation>();
  const { colors } = useTheme();
  const { t, dateLocale } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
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

  useLayoutEffect(() => {
    navigation.setOptions({
      headerRight: () => (
        <View style={{ marginRight: spacing.sm }}>
          <IconButton
            name="settings-outline"
            onPress={() => navigation.navigate('Settings')}
            color={colors.primary}
          />
        </View>
      ),
    });
  }, [navigation, colors.primary]);

  if (loading) return <LoadingScreen />;

  if (!profile) return null;

  const earnedAchievements = profile.achievements.filter((a) => a.earned);

  const shareCode = async () => {
    if (!social?.publicUserCode) return;
    // same invite as "Arkadaş ekle": code + store links
    await shareApp(t, social.publicUserCode);
  };

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
    >
      <View style={styles.profileHeader}>
        <Avatar name={profile.username} size={80} />
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8, marginTop: spacing.md }}>
          <Text style={[styles.username, { marginTop: 0 }]}>{social?.displayName ?? profile.username}</Text>
          {social?.premium && <PremiumBadge size={16} />}
        </View>
        <Text style={styles.email}>{profile.email}</Text>
        <Text style={styles.memberSince}>
          {t('profile.memberSince', {
            date: new Date(profile.memberSince).toLocaleDateString(dateLocale),
          })}
        </Text>
      </View>

      {social && (
        <View style={styles.codeCard}>
          <Text style={styles.codeLabel}>{t('profile.userCode')}</Text>
          <Text style={styles.codeValue}>{social.publicUserCode}</Text>
          <TouchableOpacity style={styles.copyBtn} onPress={shareCode}>
            <Text style={styles.copyText}>{t('common.share')}</Text>
          </TouchableOpacity>
          <Text style={styles.friendCount}>
            {t('profile.friendsCount', { count: social.friendCount })}
          </Text>
        </View>
      )}

      <View style={styles.socialRow}>
        <SocialButton
          label={t('profile.addFriend')}
          styles={styles}
          onPress={() => navigation.navigate('AddFriend')}
        />
        <SocialButton
          label={t('profile.myFriends')}
          styles={styles}
          onPress={() => navigation.navigate('Friends')}
        />
      </View>
      <View style={styles.socialRow}>
        <SocialButton
          label={t('profile.requests')}
          styles={styles}
          badge={
            social
              ? social.incomingFriendRequestCount + social.outgoingFriendRequestCount
              : undefined
          }
          onPress={() => navigation.navigate('FriendRequests')}
        />
        <SocialButton
          label={t('profile.leagueInvites')}
          styles={styles}
          badge={social?.incomingLeagueInvitationCount}
          onPress={() => navigation.navigate('IncomingLeagueInvitations')}
        />
      </View>

      <View style={styles.levelCard}>
        <Text style={styles.levelTitle}>{t('profile.level', { level: profile.level })}</Text>
        <Text style={styles.xp}>
          {t('profile.xpPoints', { xp: profile.xp, points: profile.totalPoints })}
        </Text>
        <LevelProgress level={profile.level} xp={profile.xp} styles={styles} />
        {profile.rank != null && (
          <Text style={styles.rank}>{t('profile.globalRank', { rank: profile.rank })}</Text>
        )}
      </View>

      <Text style={styles.section}>{t('profile.stats')}</Text>
      <View style={styles.grid}>
        <StatBox label={t('profile.statPredictions')} value={profile.stats.totalPredictions} styles={styles} />
        <StatBox label={t('profile.statCorrect')} value={profile.stats.correctPredictions} styles={styles} />
        <StatBox label={t('profile.statExact')} value={profile.stats.exactScorePredictions} styles={styles} />
        <StatBox label={t('profile.statAccuracy')} value={profile.stats.accuracyRate} styles={styles} />
        <StatBox label={t('profile.statStreak')} value={profile.stats.currentStreak} styles={styles} />
        <StatBox label={t('profile.statBestStreak')} value={profile.stats.bestStreak} styles={styles} />
      </View>
      <MyStatsCard onOpen={() => navigation.navigate('MyStats')} onPremium={() => navigation.navigate('Premium')} />

      <View style={styles.membership}>
        <MembershipCard onOpenPremium={() => navigation.navigate('Premium')} />
      </View>

      <View style={styles.rowBetween}>
        <Text style={styles.section}>
          {t('profile.badges', { count: profile.badges.length })}
        </Text>
        <TouchableOpacity onPress={() => navigation.navigate('Notifications')}>
          <Text style={styles.link}>
            {t('profile.notifications')}
            {social && social.unreadNotificationCount > 0
              ? ` (${social.unreadNotificationCount})`
              : ''}{' '}
            →
          </Text>
        </TouchableOpacity>
      </View>
      {profile.badges.length === 0 ? (
        <Text style={styles.muted}>{t('profile.noBadges')}</Text>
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
        {t('profile.achievements', {
          earned: earnedAchievements.length,
          total: profile.achievements.length,
        })}
      </Text>
      {profile.achievements.map((a) => (
        <View key={a.id} style={[styles.achievement, !a.earned && styles.achievementLocked]}>
          <Text style={styles.achievementIcon}>{a.earned ? '✓' : '○'}</Text>
          <View style={{ flex: 1 }}>
            <Text style={[styles.achievementName, !a.earned && styles.muted]}>{a.name}</Text>
            <Text style={styles.achievementDesc}>{a.description}</Text>
            {a.earned && a.earnedAt && (
              <Text style={styles.earnedAt}>
                {new Date(a.earnedAt).toLocaleDateString(dateLocale)}
              </Text>
            )}
          </View>
          <Text style={styles.xpReward}>+{a.xpReward} XP</Text>
        </View>
      ))}

      <ShareAppCard code={social?.publicUserCode} style={{ marginTop: spacing.lg }} />

      <TouchableOpacity style={styles.logoutBtn} onPress={onLogout}>
        <Ionicons name="log-out-outline" size={18} color={colors.danger} />
        <Text style={styles.logoutText}>{t('profile.logout')}</Text>
      </TouchableOpacity>
    </ScrollView>
  );
}

/** Same curve as the server: level L starts at 10 x (L-1)^2 XP, level 100 is the last. */
const MAX_LEVEL = 100;
const xpForLevel = (level: number) => 10 * (level - 1) * (level - 1);

function LevelProgress({ level, xp, styles }: { level: number; xp: number; styles: ReturnType<typeof createStyles> }) {
  const { t } = useTranslation();
  const current = Math.min(MAX_LEVEL, Math.max(1, level));
  if (current >= MAX_LEVEL) {
    return <Text style={styles.levelNext}>{t('profile.levelMax')}</Text>;
  }
  const from = xpForLevel(current);
  const to = xpForLevel(current + 1);
  const ratio = Math.min(1, Math.max(0, (xp - from) / (to - from)));
  return (
    <View style={{ marginTop: spacing.md }}>
      <View style={styles.levelTrack}>
        <View style={[styles.levelFill, { width: `${Math.round(ratio * 100)}%` }]} />
      </View>
      <Text style={styles.levelNext}>
        {t('profile.levelNext', { next: current + 1, left: Math.max(0, to - xp) })}
      </Text>
    </View>
  );
}

function StatBox({ label, value, styles }: { label: string; value: number; styles: ReturnType<typeof createStyles> }) {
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
  styles,
}: {
  label: string;
  badge?: number;
  onPress: () => void;
  styles: ReturnType<typeof createStyles>;
}) {
  return (
    <TouchableOpacity style={styles.socialBtn} onPress={onPress}>
      <Text style={styles.socialBtnText}>{label}</Text>
      {badge != null && badge > 0 && (
        <View style={styles.notifBadge}>
          <Text style={styles.notifBadgeText}>{badge > 99 ? '99+' : badge}</Text>
        </View>
      )}
    </TouchableOpacity>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
  membership: { marginTop: spacing.lg },
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg, paddingBottom: 40, width: '100%', maxWidth: 760, alignSelf: 'center' },
  profileHeader: { alignItems: 'center', marginBottom: spacing.md },
  username: { fontSize: 22, fontWeight: '800', textAlign: 'center', marginTop: spacing.md, color: colors.text },
  email: { color: colors.textSecondary, textAlign: 'center', marginTop: 4, fontSize: 14 },
  memberSince: { color: colors.textLight, textAlign: 'center', fontSize: 12, marginTop: 4 },
  codeCard: {
    marginTop: spacing.lg,
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: spacing.lg,
    borderWidth: 1,
    borderColor: colors.borderLight,
    alignItems: 'center',
  },
  codeLabel: { fontSize: 11, color: colors.textLight, fontWeight: '700', textTransform: 'uppercase', letterSpacing: 0.6 },
  codeValue: { fontSize: 24, fontWeight: '800', letterSpacing: 2, marginTop: spacing.sm, color: colors.primary },
  copyBtn: { marginTop: spacing.md, paddingHorizontal: spacing.xl, paddingVertical: spacing.sm, backgroundColor: colors.primary, borderRadius: radius.md },
  copyText: { color: colors.textInverse, fontWeight: '700' },
  friendCount: { marginTop: spacing.sm, color: colors.textSecondary, fontSize: 13 },
  socialRow: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
  socialBtn: {
    flex: 1, backgroundColor: colors.card, borderRadius: radius.md, padding: spacing.md,
    alignItems: 'center', borderWidth: 1, borderColor: colors.borderLight, position: 'relative',
  },
  socialBtnText: { fontWeight: '700', color: colors.primary, fontSize: 13 },
  notifBadge: {
    position: 'absolute', top: -6, right: -6, backgroundColor: colors.danger,
    borderRadius: 10, minWidth: 20, height: 20, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 4,
  },
  notifBadgeText: { color: colors.textInverse, fontSize: 11, fontWeight: '700' },
  levelCard: { backgroundColor: colors.primary, borderRadius: radius.lg, padding: spacing.lg, marginTop: spacing.lg, marginBottom: spacing.sm },
  levelTitle: { color: colors.textInverse, fontSize: 18, fontWeight: '700' },
  xp: { color: 'rgba(255,255,255,0.85)', marginTop: 4 },
  rank: { color: colors.accent, marginTop: 6, fontWeight: '600' },
  levelTrack: { height: 8, borderRadius: 4, backgroundColor: 'rgba(255,255,255,0.18)', overflow: 'hidden' },
  levelFill: { height: 8, borderRadius: 4, backgroundColor: colors.accent },
  levelNext: { color: 'rgba(255,255,255,0.85)', fontSize: 12.5, marginTop: 6 },
  section: { fontSize: 17, fontWeight: '700', marginTop: spacing.xl, marginBottom: spacing.md, color: colors.text },
  grid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
  statBox: {
    width: '30%', flexGrow: 1, backgroundColor: colors.card, borderRadius: radius.md,
    padding: spacing.md, alignItems: 'center', borderWidth: 1, borderColor: colors.borderLight,
  },
  statValue: { fontSize: 18, fontWeight: '800', color: colors.primary },
  statLabel: { fontSize: 11, color: colors.textSecondary, marginTop: 4, fontWeight: '600' },
  rowBetween: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  link: { color: colors.primary, fontWeight: '600' },
  muted: { color: colors.textMuted },
  badgeRow: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.md },
  badge: {
    backgroundColor: colors.card, borderRadius: radius.md, padding: spacing.md,
    alignItems: 'center', minWidth: 80, borderWidth: 1, borderColor: colors.borderLight,
  },
  badgeIcon: { fontSize: 24 },
  badgeName: { fontSize: 11, marginTop: 4, textAlign: 'center', fontWeight: '600', color: colors.text },
  achievement: {
    flexDirection: 'row', alignItems: 'center', backgroundColor: colors.card, borderRadius: radius.md,
    padding: spacing.md, marginBottom: spacing.sm, borderWidth: 1, borderColor: colors.borderLight, gap: spacing.md,
  },
  achievementLocked: { opacity: 0.5 },
  achievementIcon: { fontSize: 18, fontWeight: '700', color: colors.primary, width: 24 },
  achievementName: { fontWeight: '600', color: colors.text },
  achievementDesc: { fontSize: 12, color: colors.textSecondary, marginTop: 2 },
  earnedAt: { fontSize: 11, color: colors.success, marginTop: 4 },
  xpReward: { fontSize: 12, fontWeight: '700', color: colors.accent },
  logoutBtn: {
    marginTop: spacing.xxl, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: spacing.sm,
    backgroundColor: colors.dangerSoft, borderRadius: radius.md, padding: spacing.lg,
  },
  logoutText: { color: colors.danger, fontWeight: '700', fontSize: 16 },
  });
