import { useCallback, useMemo, useState } from 'react';
import {
  Alert,
  ScrollView,
  RefreshControl,
  StyleSheet,
  Text,
  View,
  TouchableOpacity,
} from 'react-native';
import { useFocusEffect, useNavigation, useRoute, type RouteProp } from '@react-navigation/native';
import { useWalletChanged } from '../stores/walletEvents';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Badge, Button, EmptyState, LoadingScreen } from '../components/ui';
import { radius, spacing, useTheme } from '../theme';
import { useTranslation } from '../i18n';
import { usePremiumGate } from '../premium/usePremiumGate';
import { useActivateLeague } from '../premium/useActivateLeague';
import { extractError, leagueJoinError } from '../utils/errors';
import { shareText } from '../utils/share';
import { creditService } from '../services/creditService';
import { rankingService } from '../services/rankingService';
import { leagueService } from '../services/leagueService';
import type { CouponContext, CreditStatus, League, LeaderboardEntry } from '../types';
import type { LeaguesStackParamList, RootStackParamList } from '../navigation/types';
import { PremiumBadge } from '../components/PremiumBadge';
import { relationIcon, usePlayerTap } from '../hooks/usePlayerTap';
import { leagueDisplayName } from '../utils/leagueName';

type Route = RouteProp<LeaguesStackParamList & RootStackParamList, 'LeagueDetail'>;
type Nav = NativeStackNavigationProp<RootStackParamList>;

export function LeagueDetailScreen() {
  const { t } = useTranslation();
  const premiumGate = usePremiumGate();
  const activateLeague = useActivateLeague(() => load());
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const route = useRoute<Route>();
  const navigation = useNavigation<Nav>();
  const { leagueId } = route.params;

  const [league, setLeague] = useState<League | null>(null);
  const [ranking, setRanking] = useState<LeaderboardEntry[]>([]);
  const [credits, setCredits] = useState<CreditStatus | null>(null);
  const [myRank, setMyRank] = useState<number | null>(null);
  const [loading, setLoading] = useState(true);
  const [joining, setJoining] = useState(false);

  const load = useCallback(async () => {
    const leagueRes = await leagueService.get(leagueId);
    const leagueData = leagueRes.data;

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
      // this league's wallet (a user can be in several private leagues)
      const creditRes = leagueData.myRole ? await creditService.getLeague(leagueId).catch(() => null) : null;
      if (creditRes) setCredits(creditRes.data);
    } else {
      rankRes = await rankingService.public(leagueId, 'ALL_TIME');
      meRes = await rankingService.publicMe(leagueId, 'ALL_TIME').catch(() => null);
      const creditRes = leagueData.myRole ? await creditService.getLeague(leagueId).catch(() => null) : null;
      if (creditRes) setCredits(creditRes.data);
    }

    setLeague(leagueData);
    setRanking(rankRes.data);
    setMyRank(meRes?.data.rank ?? null);
    setLoading(false);
  }, [leagueId]);
  const onPlayerTap = usePlayerTap(load);

  // reload when coming back from this league's coupon screen: the balance changed
  useFocusEffect(
    useCallback(() => {
      load();
    }, [load])
  );
  useWalletChanged(load);

  const shareInvite = async () => {
    if (!league?.inviteCode) return;
    await shareText(
      t('leagueDetail.shareMessage', { name: league.name, code: league.inviteCode }),
      undefined,
      t('share.copied')
    );
  };

  const handleJoin = async () => {
    setJoining(true);
    try {
      await leagueService.joinPublic(leagueId);
      await load();
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), leagueJoinError(e));
      load();
    } finally {
      setJoining(false);
    }
  };

  const confirmLeave = () => {
    if (!league) return;
    const lines = [t('leagueDetail.leaveBody')];
    if (league.leaveCooldownDays) lines.push(t('leagueDetail.leaveCooldown', { days: league.leaveCooldownDays }));
    if (league.leaveVacatesActive) lines.push(t('leagueDetail.leaveVacates', { days: league.activeChangeDays ?? 30 }));
    Alert.alert(t('leagueDetail.leaveTitle'), lines.join('\n\n'), [
      { text: t('common.cancel'), style: 'cancel' },
      {
        text: t('leagueDetail.leaveConfirm'),
        style: 'destructive',
        onPress: async () => {
          try {
            await leagueService.leave(league.id);
            navigation.goBack();
          } catch (e) {
            Alert.alert(t('common.error'), extractError(e));
          }
        },
      },
    ]);
  };

  const confirmRemove = (entry: LeaderboardEntry) => {
    if (!league) return;
    Alert.alert(t('leagueDetail.removeTitle'), t('leagueDetail.removeBody', { name: entry.username }), [
      { text: t('common.cancel'), style: 'cancel' },
      {
        text: t('leagueDetail.removeConfirm'),
        style: 'destructive',
        onPress: async () => {
          try {
            await leagueService.removeMember(league.id, entry.userId);
            await load();
          } catch (e) {
            Alert.alert(t('common.error'), extractError(e));
          }
        },
      },
    ]);
  };

  const isFull = league != null && league.leagueType !== 'GLOBAL' && league.memberCount >= league.maxMembers;
  const canJoin = league?.leagueType === 'PUBLIC' && league.myRole == null && !league.removedFromLeague && !isFull;
  const isOwner = league?.myRole === 'OWNER' && league.leagueType !== 'GLOBAL';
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
      leagueName: leagueDisplayName(league.name, league.leagueType, t),
    });
  };

  const leagueTypeLabel =
    league?.leagueType === 'GLOBAL'
      ? t('common.global')
      : league?.leagueType === 'PUBLIC'
        ? t('common.public')
        : t('common.private');

  if (loading || !league) return <LoadingScreen />;

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
    >
          <View style={styles.titleRow}>
            <Text style={styles.title}>{leagueDisplayName(league.name, league.leagueType, t)}</Text>
            <Badge
              label={leagueTypeLabel}
              variant={league.leagueType === 'GLOBAL' ? 'success' : league.leagueType === 'PUBLIC' ? 'accent' : 'default'}
            />
          </View>
          {league.description ? (
            <Text style={styles.desc}>{league.description}</Text>
          ) : null}
          <Text style={styles.meta}>
            {league.memberCount} {t('common.members')} · {league.season}
          </Text>

          {isMember && credits && (
            <View style={styles.creditBox}>
              <Text style={styles.creditLabel}>{t('leagueDetail.yourCredits')}</Text>
              <Text style={styles.creditValue}>{credits.credits}</Text>
              {myRank != null && (
                <Text style={styles.creditMeta}>{t('leagueDetail.yourRank', { rank: myRank })}</Text>
              )}
            </View>
          )}

          {isMember && (
            league.readOnly ? (
              <View style={styles.readOnlyBox}>
                <Text style={styles.readOnlyTitle}>{t('premium.readOnly')}</Text>
                <Text style={styles.readOnlyText}>{t('premium.readOnlyHint')}</Text>
                <Button
                  title={t('premium.makeActive')}
                  variant="outline"
                  onPress={() => activateLeague(league.id, league.name)}
                  style={styles.actionSpacing}
                />
                <Button
                  title={t('premium.subscribe')}
                  onPress={() => navigation.navigate('Premium')}
                  style={styles.actionSpacing}
                />
              </View>
            ) : (
              <Button title={t('leagueDetail.makeCoupon')} onPress={openCoupon} style={styles.actionSpacing} />
            )
          )}

          {league.myRole == null && league.leagueType !== 'GLOBAL' && (league.removedFromLeague || isFull) && (
            <View style={styles.infoBox}>
              <Ionicons name="lock-closed" size={18} color={colors.textMuted} />
              <Text style={styles.infoText}>
                {league.removedFromLeague
                  ? t('leagueDetail.removedInfo')
                  : t('leagueDetail.fullInfo', { current: league.memberCount, max: league.maxMembers })}
              </Text>
            </View>
          )}

          {canJoin && (
            <Button
              title={t('leagueDetail.joinLeague')}
              onPress={handleJoin}
              loading={joining}
              style={styles.actionSpacing}
            />
          )}

          {(league.myRole === 'OWNER' || league.myRole === 'ADMIN') &&
            league.leagueType !== 'GLOBAL' && (
            <Button
              title={t('leagueDetail.inviteFriends')}
              onPress={() =>
                navigation.navigate('LeagueInviteFriends', {
                  leagueId: league.id,
                  leagueName: leagueDisplayName(league.name, league.leagueType, t),
                })
              }
              variant="outline"
              style={styles.actionSpacing}
            />
          )}

          {league.inviteCode && league.myRole === 'OWNER' && (
            <View style={styles.inviteBox}>
              <Text style={styles.inviteLabel}>{t('leagueDetail.inviteQr')}</Text>
              <Text style={styles.inviteCode}>{league.inviteCode}</Text>
              <Button
                title={t('leagueDetail.shareCode')}
                onPress={shareInvite}
                variant="secondary"
                size="sm"
                style={styles.shareBtn}
              />
            </View>
          )}

          <Text style={styles.section}>{t('leagueDetail.ranking')}</Text>
          {ranking.length === 0 ? (
            <EmptyState title={t('leagueDetail.emptyRanking')} />
          ) : (
            ranking.slice(0, 20).map((e) => {
              const icon = relationIcon(e.relation);
              return (
                <TouchableOpacity key={e.userId} style={styles.rankRow} onPress={() => onPlayerTap(e)} disabled={!icon} activeOpacity={0.75}>
                  <Text style={styles.rankNum}>#{e.rank}</Text>
                  <View style={styles.rankNameWrap}>
                    <Text style={styles.rankName} numberOfLines={1}>{e.username}</Text>
                    {e.premium && <PremiumBadge size={11} />}
                  </View>
                  <Text style={styles.rankPts}>{e.totalPoints}p</Text>
                  {icon && <Ionicons name={icon} size={15} color={colors.textLight} style={{ marginLeft: 6 }} />}
                  {isOwner && e.userId !== league.ownerId && (
                    <TouchableOpacity
                      onPress={() => confirmRemove(e)}
                      hitSlop={{ top: 10, bottom: 10, left: 10, right: 10 }}
                      accessibilityLabel={t('leagueDetail.removeTitle')}
                      style={styles.removeBtn}
                    >
                      <Ionicons name="person-remove-outline" size={17} color={colors.danger} />
                    </TouchableOpacity>
                  )}
                </TouchableOpacity>
              );
            })
          )}

          {league.canLeave && (
            <TouchableOpacity style={styles.leaveBtn} onPress={confirmLeave} activeOpacity={0.8}>
              <Ionicons name="exit-outline" size={18} color={colors.danger} />
              <Text style={styles.leaveText}>{t('leagueDetail.leave')}</Text>
            </TouchableOpacity>
          )}

    </ScrollView>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg, paddingBottom: spacing.xxxl },
  titleRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: spacing.sm },
  title: { fontSize: 22, fontWeight: '700', color: colors.text, flex: 1 },
  desc: { color: colors.textMuted, marginTop: spacing.sm, lineHeight: 20 },
  meta: { color: colors.textLight, marginTop: spacing.xs, marginBottom: spacing.lg },
  infoBox: {
    flexDirection: 'row', alignItems: 'center', gap: spacing.sm, padding: spacing.md,
    borderRadius: radius.md, backgroundColor: colors.card, borderWidth: 1, borderColor: colors.border,
    marginTop: spacing.sm,
  },
  infoText: { flex: 1, color: colors.textMuted, fontWeight: '600', lineHeight: 19 },
  removeBtn: { marginLeft: spacing.sm, padding: 4 },
  leaveBtn: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8,
    marginTop: spacing.xl, paddingVertical: 13, borderRadius: radius.md, backgroundColor: colors.danger + '14',
  },
  leaveText: { color: colors.danger, fontWeight: '700', fontSize: 15 },
  creditBox: {
    backgroundColor: colors.successBg,
    borderRadius: radius.md,
    padding: spacing.md,
    marginBottom: spacing.md,
    alignItems: 'center',
  },
  creditLabel: { color: colors.success, fontWeight: '600' },
  creditValue: { fontSize: 28, fontWeight: '700', color: colors.primary, marginTop: spacing.xs },
  creditMeta: { color: colors.textMuted, marginTop: spacing.xs },
  actionSpacing: { marginBottom: spacing.md },
  readOnlyBox: {
    backgroundColor: colors.card,
    borderRadius: 16,
    borderWidth: 1,
    borderColor: colors.borderLight,
    padding: spacing.lg,
    marginBottom: spacing.md,
  },
  readOnlyTitle: { fontSize: 15, fontWeight: '800', color: colors.text, marginBottom: 4 },
  readOnlyText: { fontSize: 13, color: colors.textSecondary, lineHeight: 18, marginBottom: spacing.md },
  inviteBox: {
    backgroundColor: colors.primary,
    borderRadius: radius.lg,
    padding: spacing.lg,
    marginBottom: spacing.xl,
    alignItems: 'center',
  },
  inviteLabel: { color: 'rgba(255,255,255,0.8)', fontSize: 13 },
  inviteCode: {
    color: colors.textInverse,
    fontSize: 28,
    fontWeight: '700',
    letterSpacing: 4,
    marginVertical: spacing.sm,
  },
  shareBtn: { marginTop: spacing.xs },
  section: { fontSize: 17, fontWeight: '700', marginTop: spacing.lg, marginBottom: spacing.md, color: colors.text },
  rankRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingVertical: spacing.md,
    borderBottomWidth: 1,
    borderColor: colors.border,
  },
  rankNum: { width: 36, fontWeight: '700', color: colors.primary },
  rankNameWrap: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 6 },
  rankName: { flexShrink: 1, color: colors.text },
  rankPts: { fontWeight: '600', color: colors.text },
  });
