import { useCallback, useEffect, useState } from 'react';
import {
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
import Ionicons from '@expo/vector-icons/Ionicons';
import { Avatar, Badge, Button, LoadingScreen } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { FriendProfile } from '../types';
import { PremiumBadge } from '../components/PremiumBadge';
import { HeadToHeadCard } from '../components/HeadToHeadCard';
import { FriendCouponsCard } from '../components/FriendCouponsCard';
import { PublicStatsCard } from '../components/PublicStatsCard';
import { usePremium } from '../premium/PremiumContext';
import type { RootStackParamList } from '../navigation/types';
import { leagueDisplayName } from '../utils/leagueName';

export function FriendProfileScreen() {
  const { t, dateLocale } = useTranslation();
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const route = useRoute<RouteProp<RootStackParamList, 'FriendProfile'>>();
  const { userId } = route.params;
  const [profile, setProfile] = useState<FriendProfile | null>(null);
  const [loading, setLoading] = useState(true);
  const [followBusy, setFollowBusy] = useState(false);
  const premium = !!usePremium().status?.premium;

  const load = useCallback(async () => {
    try {
      const { data } = await friendService.getProfile(userId);
      setProfile(data);
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e), [{ text: t('common.ok'), onPress: () => navigation.goBack() }]);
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
      Alert.alert(t('common.error'), extractError(e));
    }
  };

  const toggleFollow = async () => {
    if (!profile) return;
    if (!premium) {
      navigation.navigate('Premium');
      return;
    }
    setFollowBusy(true);
    try {
      if (profile.following) await friendService.unfollow(userId);
      else await friendService.follow(userId);
      await load();
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setFollowBusy(false);
    }
  };

  const removeFriend = () => {
    Alert.alert(t('friends.removeFriend'), t('friends.removeSure'), [
      { text: t('common.cancel'), style: 'cancel' },
      {
        text: t('common.remove'),
        style: 'destructive',
        onPress: async () => {
          try {
            await friendService.removeFriend(userId);
            await load();
          } catch (e) {
            Alert.alert(t('common.error'), extractError(e));
          }
        },
      },
    ]);
  };

  if (loading || !profile) return <LoadingScreen />;

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
    >
      <Avatar name={profile.username} size={80} />
      <View style={styles.nameRow}>
        <Text style={styles.name}>{profile.displayName ?? profile.username}</Text>
        {profile.premium && <PremiumBadge size={16} />}
      </View>
      <Text style={styles.code}>{profile.publicUserCode}</Text>
      {profile.globalRank != null && (
        <View style={styles.rankRow}>
          <Ionicons name="trophy" size={16} color={colors.gold} />
          <Text style={styles.rank}>{t('friends.globalRank', { rank: profile.globalRank })}</Text>
        </View>
      )}
      <Text style={styles.points}>
        {t('friends.profileMeta', { points: profile.totalPoints, count: profile.friendCount })}
      </Text>
      {(profile.level != null || profile.followerCount != null) && (
        <Text style={styles.points}>
          {[
            profile.level != null ? t('profile.level', { level: profile.level }) : null,
            profile.followerCount != null ? t('follow.followers', { count: profile.followerCount }) : null,
          ].filter(Boolean).join(' · ')}
        </Text>
      )}

      {!profile.blocked && profile.following !== undefined && (
        <TouchableOpacity
          style={[styles.followBtn, profile.following && styles.followBtnOn]}
          onPress={toggleFollow}
          disabled={followBusy}
          activeOpacity={0.85}
        >
          <Ionicons
            name={!premium ? 'lock-closed' : profile.following ? 'notifications' : 'notifications-outline'}
            size={16}
            color={profile.following ? colors.textInverse : colors.gold}
          />
          <Text style={[styles.followText, profile.following && styles.followTextOn]}>
            {profile.following ? t('follow.following') : t('follow.follow')}
          </Text>
        </TouchableOpacity>
      )}
      {!profile.blocked && profile.following === false && (
        <Text style={styles.followHint}>{premium ? t('follow.hint') : t('follow.premiumHint')}</Text>
      )}

      <View style={styles.actions}>
        {profile.friend ? (
          <>
            <Button
              title={t('friends.inviteToLeagueBtn')}
              onPress={() =>
                navigation.navigate('LeagueInviteFriends', { preselectedFriendId: userId })
              }
            />
            <Button title={t('friends.removeFriend')} onPress={removeFriend} variant="outline" />
          </>
        ) : profile.pendingOutgoing ? (
          <Text style={styles.status}>{t('friends.requestSentLabel')}</Text>
        ) : profile.pendingIncoming ? (
          <Text style={styles.status}>{t('friends.incomingHint')}</Text>
        ) : !profile.blocked ? (
          <Button title={t('friends.addFriendBtn')} onPress={sendRequest} />
        ) : (
          <Text style={styles.muted}>{t('friends.blockedUser')}</Text>
        )}
      </View>

      {profile.friend && !profile.blocked && (
        <HeadToHeadCard friendId={userId} onOpenPremium={() => navigation.navigate('Premium')} />
      )}

      {!profile.blocked && profile.stats && <PublicStatsCard stats={profile.stats} />}

      {!profile.blocked && (
        <FriendCouponsCard
          username={profile.displayName ?? profile.username}
          onOpen={() => navigation.navigate('FriendCoupons', { userId, username: profile.displayName ?? profile.username })}
          onPremium={() => navigation.navigate('Premium')}
        />
      )}

      {profile.sharedLeagues.length > 0 && (
        <>
          <Text style={styles.section}>{t('friends.mutualLeagues')}</Text>
          {profile.sharedLeagues.map((l) => (
            <TouchableOpacity
              key={l.id}
              style={styles.leagueCard}
              onPress={() => navigation.navigate('LeagueDetail', { leagueId: l.id })}
            >
              <Text style={styles.leagueName}>{leagueDisplayName(l.name, l.leagueType, t)}</Text>
              <View style={styles.leagueMetaRow}>
                <Badge
                  label={l.leagueType === 'GLOBAL' ? 'Global' : l.leagueType === 'PRIVATE' ? t('common.private') : t('common.public')}
                  variant={l.leagueType === 'GLOBAL' ? 'success' : l.leagueType === 'PRIVATE' ? 'default' : 'accent'}
                />
                <Text style={styles.leagueMeta}>{l.memberCount} {t('common.members')}</Text>
              </View>
            </TouchableOpacity>
          ))}
        </>
      )}

      {profile.friendsSince && (
        <Text style={styles.since}>
          {t('friends.friendSince', {
            date: new Date(profile.friendsSince).toLocaleDateString(dateLocale),
          })}
        </Text>
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg, paddingBottom: spacing.xxxl, alignItems: 'center' },
  nameRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginTop: spacing.md },
  name: { fontSize: 22, fontWeight: '700', color: colors.text },
  code: { color: colors.textMuted, marginTop: spacing.xs },
  rankRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.sm },
  rank: { color: colors.gold, fontWeight: '600' },
  points: { color: colors.textMuted, marginTop: spacing.xs },
  actions: { width: '100%', marginTop: spacing.xl, gap: spacing.sm },
  status: { textAlign: 'center', color: colors.textMuted },
  muted: { color: colors.textMuted },
  followBtn: {
    flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.md,
    paddingVertical: 8, paddingHorizontal: spacing.lg, borderRadius: 999, borderWidth: 1.5, borderColor: colors.gold,
  },
  followBtnOn: { backgroundColor: colors.gold },
  followText: { color: colors.gold, fontWeight: '800' },
  followTextOn: { color: colors.textInverse },
  followHint: { color: colors.textLight, fontSize: 12, marginTop: spacing.xs, textAlign: 'center' },
  section: { alignSelf: 'flex-start', fontSize: 17, fontWeight: '700', marginTop: spacing.xxl, marginBottom: spacing.md, color: colors.text },
  leagueCard: {
    width: '100%',
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    marginBottom: spacing.sm,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  leagueName: { fontWeight: '700', color: colors.text },
  leagueMetaRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginTop: spacing.sm },
  leagueMeta: { color: colors.textMuted, fontSize: 12 },
  since: { marginTop: spacing.xl, color: colors.textLight, fontSize: 12 },
});
