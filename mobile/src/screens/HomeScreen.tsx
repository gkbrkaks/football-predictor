import { useCallback, useEffect, useMemo, useState } from 'react';
import { Alert, RefreshControl, ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useNavigation } from '@react-navigation/native';
import type { CompositeNavigationProp } from '@react-navigation/native';
import type { BottomTabNavigationProp } from '@react-navigation/bottom-tabs';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { useTranslation } from '../i18n';
import { usePremiumGate } from '../premium/usePremiumGate';
import { useActivateLeague } from '../premium/useActivateLeague';
import { LeagueArenaCard } from '../components/LeagueArenaCard';
import { Button, IconButton, Input, LoadingScreen, ModalSheet } from '../components/ui';
import { spacing, useTheme } from '../theme';
import { useResponsive } from '../hooks/useResponsive';
import { extractError } from '../utils/errors';
import { homeService } from '../services/homeService';
import { leagueService } from '../services/leagueService';
import { notificationService } from '../services/notificationService';
import type { CouponContext, HomeSummary } from '../types';
import type { RootStackParamList } from '../navigation/types';

type Nav = CompositeNavigationProp<
  BottomTabNavigationProp<{ Home: undefined }>,
  NativeStackNavigationProp<RootStackParamList>
>;

export function HomeScreen() {
  const { t } = useTranslation();
  const premiumGate = usePremiumGate();
  const activateLeague = useActivateLeague(() => load());
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const { isTablet, contentMaxWidth } = useResponsive();
  const navigation = useNavigation<Nav>();
  const [summary, setSummary] = useState<HomeSummary | null>(null);
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [joinModal, setJoinModal] = useState(false);
  const [createModal, setCreateModal] = useState(false);
  const [inviteCode, setInviteCode] = useState('');
  const [leagueName, setLeagueName] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const load = useCallback(async () => {
    try {
      const [summaryRes, unreadRes] = await Promise.all([
        homeService.getSummary(),
        notificationService.unreadCount().catch(() => ({ data: { count: 0 } })),
      ]);
      setSummary(summaryRes.data);
      setUnread(unreadRes.data.count);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 15000);
    return () => clearInterval(interval);
  }, [load]);

  const openCoupon = (context: CouponContext, leagueId?: number, leagueName?: string) => {
    navigation.navigate('CouponMatches', { context, leagueId, leagueName: leagueName ?? t('common.globalLeague') });
  };

  const handleCreatePrivate = async () => {
    if (!leagueName.trim()) { Alert.alert(t('common.error'), t('home.enterLeagueName')); return; }
    setSubmitting(true);
    try {
      const { data } = await leagueService.createPrivate(leagueName.trim());
      setCreateModal(false);
      setLeagueName('');
      await load();
      navigation.navigate('LeagueInviteFriends', { leagueId: data.id, leagueName: data.name });
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  const handleJoinPrivate = async () => {
    if (!inviteCode.trim()) { Alert.alert(t('common.error'), t('home.enterInviteCode')); return; }
    setSubmitting(true);
    try {
      await leagueService.joinPrivate(inviteCode.trim().toUpperCase());
      setJoinModal(false);
      setInviteCode('');
      await load();
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading || !summary) return <LoadingScreen />;

  const { global, privateLeague, publicLeague } = summary;
  // several leagues per type for premium users; one (or an empty "create/join" card) otherwise
  const privateCards = summary.privateLeagues?.length ? summary.privateLeagues : [privateLeague];
  const publicCards = summary.publicLeagues?.length ? summary.publicLeagues : [publicLeague];
  const canAddPrivate = summary.canAddPrivate ?? !privateLeague.joined;
  const canAddPublic = summary.canAddPublic ?? !publicLeague.joined;
  const hasLeagues = privateLeague.joined || publicLeague.joined;

  return (
    <>
      <ScrollView
        style={styles.container}
        contentContainerStyle={[styles.content, { maxWidth: contentMaxWidth }]}
        refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => { setRefreshing(true); load(); }} tintColor={colors.primary} />}
      >
        <View style={styles.header}>
          <View>
            <Text style={styles.greeting}>{t('home.arenas')}</Text>
            <Text style={styles.subtitle}>{t('home.arenasHint')}</Text>
          </View>
          <IconButton name="notifications" onPress={() => navigation.navigate('Notifications')} badge={unread} />
        </View>

        <View style={[styles.grid, isTablet && styles.gridWide]}>
        <View style={[styles.cell, isTablet && styles.cellHero]}>
        <LeagueArenaCard
          hero
          card={global}
          title={t('common.globalLeague')}
          accent={colors.global}
          icon="earth"
          onPress={() => global.leagueId && navigation.navigate('LeagueDetail', { leagueId: global.leagueId })}
          onCoupon={() => openCoupon('GLOBAL', global.leagueId, global.leagueName)}
        />
        </View>
        {privateCards.map((card) => (
          <View key={`p-${card.leagueId ?? 'empty'}`} style={[styles.cell, isTablet && styles.cellHalf]}>
            <LeagueArenaCard
              card={card}
              title={card.joined && privateCards.length > 1 ? card.leagueName ?? t('common.privateLeague') : t('common.privateLeague')}
              accent={colors.private}
              icon="lock-closed"
              onPress={() => card.joined && card.leagueId
                ? navigation.navigate('LeagueDetail', { leagueId: card.leagueId })
                : setJoinModal(true)}
              onCreate={() => setCreateModal(true)}
              onJoin={() => setJoinModal(true)}
              onCoupon={card.joined ? () => openCoupon('PRIVATE_LEAGUE', card.leagueId, card.leagueName) : undefined}
              onActivate={card.leagueId ? () => activateLeague(card.leagueId!, card.leagueName ?? '') : undefined}
              onPremium={() => navigation.navigate('Premium')}
            />
          </View>
        ))}

        {publicCards.map((card) => (
          <View key={`u-${card.leagueId ?? 'empty'}`} style={[styles.cell, isTablet && styles.cellHalf]}>
            <LeagueArenaCard
              card={card}
              title={card.joined && publicCards.length > 1 ? card.leagueName ?? t('common.publicLeague') : t('common.publicLeague')}
              accent={colors.public}
              icon="people"
              onPress={() => card.joined && card.leagueId
                ? navigation.navigate('LeagueDetail', { leagueId: card.leagueId })
                : navigation.getParent()?.navigate('Leagues')}
              onJoin={() => navigation.getParent()?.navigate('Leagues')}
              onCoupon={card.joined ? () => openCoupon('PUBLIC_LEAGUE', card.leagueId, card.leagueName) : undefined}
              onActivate={card.leagueId ? () => activateLeague(card.leagueId!, card.leagueName ?? '') : undefined}
              onPremium={() => navigation.navigate('Premium')}
            />
          </View>
        ))}
        </View>

        {/* "add another" only for types the user already has (empty cards carry their own create/join) */}
        {((privateLeague.joined && canAddPrivate) || (publicLeague.joined && canAddPublic)) && (
          <View style={styles.addRow}>
            {privateLeague.joined && canAddPrivate && (
              <TouchableOpacity style={styles.addBtn} onPress={() => setCreateModal(true)} activeOpacity={0.85}>
                <Ionicons name="add-circle-outline" size={18} color={colors.private} />
                <Text style={[styles.addText, { color: colors.private }]}>{t('common.privateLeague')}</Text>
              </TouchableOpacity>
            )}
            {publicLeague.joined && canAddPublic && (
              <TouchableOpacity style={styles.addBtn} onPress={() => navigation.getParent()?.navigate('Leagues')} activeOpacity={0.85}>
                <Ionicons name="add-circle-outline" size={18} color={colors.public} />
                <Text style={[styles.addText, { color: colors.public }]}>{t('common.publicLeague')}</Text>
              </TouchableOpacity>
            )}
          </View>
        )}

        {!summary.premium && hasLeagues && (!canAddPrivate || !canAddPublic) && (
          <TouchableOpacity style={styles.upsell} onPress={() => navigation.navigate('Premium')} activeOpacity={0.9}>
            <View style={styles.upsellIcon}>
              <Ionicons name="diamond" size={20} color={colors.onSelection} />
            </View>
            <View style={styles.upsellBody}>
              <Text style={styles.upsellTitle}>{t('premium.upsellTitle')}</Text>
              <Text style={styles.upsellText}>{t('premium.upsellText')}</Text>
            </View>
            <Ionicons name="chevron-forward" size={18} color={colors.onHero} />
          </TouchableOpacity>
        )}
      </ScrollView>

      <ModalSheet visible={createModal} title={t('home.createPrivateLeague')} onClose={() => setCreateModal(false)}>
        <Input placeholder={t('home.leagueName')} value={leagueName} onChangeText={setLeagueName} />
        <Button title={t('common.create')} onPress={handleCreatePrivate} loading={submitting} />
        <Button title={t('common.cancel')} onPress={() => setCreateModal(false)} variant="ghost" />
      </ModalSheet>

      <ModalSheet visible={joinModal} title={t('home.joinWithCode')} onClose={() => setJoinModal(false)}>
        <Input placeholder={t('home.inviteCode')} autoCapitalize="characters" value={inviteCode} onChangeText={setInviteCode} />
        <Button title={t('common.join')} onPress={handleJoinPrivate} loading={submitting} />
        <Button title={t('common.cancel')} onPress={() => setJoinModal(false)} variant="ghost" />
      </ModalSheet>
    </>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, paddingBottom: spacing.xxxl, width: '100%', alignSelf: 'center' },
    grid: { gap: spacing.md },
    gridWide: { flexDirection: 'row', flexWrap: 'wrap' },
    cell: { flexDirection: 'row' },
    cellHero: { flexBasis: '100%' },
    cellHalf: { flexBasis: '48%', flexGrow: 1 },
    addRow: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
    addBtn: {
      flex: 1,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      gap: 6,
      paddingVertical: 12,
      borderRadius: 12,
      borderWidth: 1,
      borderStyle: 'dashed',
      borderColor: colors.border,
      backgroundColor: colors.card,
    },
    addText: { fontWeight: '700', fontSize: 14 },
    upsell: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      marginTop: spacing.md,
      backgroundColor: colors.hero,
      borderRadius: 16,
      padding: spacing.lg,
    },
    upsellIcon: {
      width: 40,
      height: 40,
      borderRadius: 20,
      backgroundColor: colors.selection,
      alignItems: 'center',
      justifyContent: 'center',
    },
    upsellBody: { flex: 1 },
    upsellTitle: { color: colors.onHero, fontWeight: '800', fontSize: 15 },
    upsellText: { color: colors.onHeroMuted, fontSize: 13, marginTop: 2, lineHeight: 18 },
    header: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: spacing.lg },
    greeting: { fontSize: 26, fontWeight: '800', color: colors.text, letterSpacing: -0.5 },
    subtitle: { fontSize: 14, color: colors.textSecondary, marginTop: 4 },
  });
}
