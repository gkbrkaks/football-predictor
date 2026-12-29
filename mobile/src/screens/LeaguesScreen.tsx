import { useCallback, useMemo, useState } from 'react';
import {
  Alert,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useFocusEffect, useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Badge, Button, EmptyState, Input, LoadingScreen, ModalSheet, SegmentedControl } from '../components/ui';
import { radius, spacing, useTheme } from '../theme';
import { useTranslation } from '../i18n';
import { usePremiumGate } from '../premium/usePremiumGate';
import { errorCode, extractError, isPremiumRequired, leagueJoinError } from '../utils/errors';
import { InlineError } from '../components/InlineError';
import { leagueService } from '../services/leagueService';
import type { League, LeagueType } from '../types';
import type { LeaguesStackParamList } from '../navigation/types';
import { leagueDisplayName } from '../utils/leagueName';

export function LeaguesScreen() {
  const { t } = useTranslation();
  const premiumGate = usePremiumGate();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const navigation = useNavigation<NativeStackNavigationProp<LeaguesStackParamList>>();
  const leagueTypeOptions = useMemo(
    () => [
      { key: 'PRIVATE' as const, label: t('common.private') },
      { key: 'PUBLIC' as const, label: t('common.public') },
    ],
    [t]
  );
  const [myLeagues, setMyLeagues] = useState<League[]>([]);
  const [publicLeagues, setPublicLeagues] = useState<League[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [showJoin, setShowJoin] = useState(false);
  const [joinError, setJoinError] = useState<string | null>(null);
  const [newName, setNewName] = useState('');
  const [newType, setNewType] = useState<LeagueType>('PRIVATE');
  const [inviteCode, setInviteCode] = useState('');
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      const [mineRes, publicRes] = await Promise.all([
        leagueService.list(),
        leagueService.listPublic(),
      ]);
      setMyLeagues(mineRes.data);
      setPublicLeagues(publicRes.data);
    } finally {
      setLoading(false);
    }
  }, []);

  // reload whenever the tab comes back into view (e.g. after leaving a league on its detail screen)
  useFocusEffect(
    useCallback(() => {
      load();
    }, [load])
  );

  const handleCreate = async () => {
    if (!newName.trim()) {
      Alert.alert(t('common.error'), t('leagues.nameRequired'));
      return;
    }
    setSaving(true);
    try {
      const { data } = await leagueService.create(newName.trim(), newType);
      setShowCreate(false);
      setNewName('');
      await load();
      if (newType === 'PRIVATE') {
        const root = navigation.getParent()?.getParent();
        root?.navigate('LeagueInviteFriends', {
          leagueId: data.id,
          leagueName: data.name,
        });
      } else {
        Alert.alert(
          t('leagues.created'),
          t('leagues.createdPublic')
        );
      }
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSaving(false);
    }
  };

  const handleJoinByCode = async () => {
    if (!inviteCode.trim()) {
      setJoinError(t('leagues.codeRequired'));
      return;
    }
    setSaving(true);
    setJoinError(null);
    try {
      const { data } = await leagueService.join(inviteCode.trim().toUpperCase());
      setShowJoin(false);
      setInviteCode('');
      await load();
      navigation.navigate('LeagueDetail', { leagueId: data.id });
    } catch (e) {
      if (isPremiumRequired(e)) {
        setShowJoin(false); // the paywall alert must not open behind the sheet
        premiumGate(e);
      } else {
        setJoinError(leagueJoinError(e));
      }
    } finally {
      setSaving(false);
    }
  };

  const closeJoin = () => {
    setShowJoin(false);
    setJoinError(null);
  };

  const handleJoinPublic = async (leagueId: number) => {
    setSaving(true);
    try {
      const { data } = await leagueService.joinPublic(leagueId);
      await load();
      navigation.navigate('LeagueDetail', { leagueId: data.id });
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), leagueJoinError(e));
      if (errorCode(e) === 'LEAGUE_FULL') load();
    } finally {
      setSaving(false);
    }
  };

  const leagueTypeBadge = (type: League['leagueType']) => {
    if (type === 'GLOBAL') return { label: t('common.global'), variant: 'success' as const };
    if (type === 'PUBLIC') return { label: t('common.public'), variant: 'accent' as const };
    return { label: t('common.private'), variant: 'default' as const };
  };

  const renderLeagueCard = (item: League, showJoin?: boolean) => {
    const badge = leagueTypeBadge(item.leagueType);
    return (
      <View key={item.id} style={styles.card}>
        <TouchableOpacity
          onPress={() => navigation.navigate('LeagueDetail', { leagueId: item.id })}
          disabled={showJoin}
        >
          <View style={styles.cardHeader}>
            <Text style={styles.cardTitle}>{leagueDisplayName(item.name, item.leagueType, t)}</Text>
            <Badge label={badge.label} variant={badge.variant} />
          </View>
          <Text
            style={[
              styles.cardMeta,
              item.leagueType !== 'GLOBAL' && item.memberCount >= item.maxMembers - 2 && { color: colors.warning, fontWeight: '700' },
            ]}
          >
            {item.leagueType === 'GLOBAL'
              ? t('leagues.membersSeasonGlobal', { current: item.memberCount, season: item.season })
              : t('leagues.membersSeason', {
                  current: item.memberCount,
                  max: item.maxMembers,
                  season: item.season,
                })}
          </Text>
          {item.description ? <Text style={styles.desc}>{item.description}</Text> : null}
          {item.myRole === 'OWNER' && item.inviteCode && (
            <View style={styles.inviteHintRow}>
              <Ionicons name="key" size={14} color={colors.primary} />
              <Text style={styles.inviteHint}>
                {t('leagues.inviteCodeLabel', { code: item.inviteCode })}
              </Text>
            </View>
          )}
        </TouchableOpacity>
        {showJoin && (item.memberCount >= item.maxMembers ? (
          <View style={styles.fullTag}>
            <Ionicons name="lock-closed" size={14} color={colors.textMuted} />
            <Text style={styles.fullTagText}>
              {t('leagues.fullTag', { current: item.memberCount, max: item.maxMembers })}
            </Text>
          </View>
        ) : (
          <Button
            title={t('common.join')}
            onPress={() => handleJoinPublic(item.id)}
            loading={saving}
            size="sm"
            style={styles.joinPublicBtn}
          />
        ))}
      </View>
    );
  };

  return (
    <View style={styles.container}>
      <View style={styles.actions}>
        <Button
          title={t('leagues.create')}
          onPress={() => setShowCreate(true)}
          size="sm"
          style={styles.actionBtn}
        />
        <Button
          title={t('leagues.joinWithCode')}
          onPress={() => setShowJoin(true)}
          variant="outline"
          size="sm"
          style={styles.actionBtn}
        />
      </View>

      {loading ? (
        <LoadingScreen />
      ) : (
        <FlatList
          data={[]}
          renderItem={() => null}
          refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
          ListHeaderComponent={
            <>
              <Text style={styles.sectionTitle}>{t('leagues.myLeagues')}</Text>
              {myLeagues.length === 0 ? (
                <EmptyState title={t('leagues.emptyMy')} />
              ) : (
                myLeagues.map((l) => renderLeagueCard(l))
              )}

              <Text style={styles.sectionTitle}>{t('leagues.publicLeagues')}</Text>
              {publicLeagues.length === 0 ? (
                <EmptyState title={t('leagues.emptyPublic')} />
              ) : (
                [...publicLeagues]
                  .sort((a, b) => Number(a.memberCount >= a.maxMembers) - Number(b.memberCount >= b.maxMembers))
                  .map((l) => renderLeagueCard(l, true))
              )}
            </>
          }
        />
      )}

      <ModalSheet visible={showCreate} title={t('leagues.newLeague')} onClose={() => setShowCreate(false)}>
        <Input placeholder={t('leagues.leagueName')} value={newName} onChangeText={setNewName} />
        <SegmentedControl options={leagueTypeOptions} value={newType} onChange={setNewType} />
        <Text style={styles.typeHint}>
          {newType === 'PUBLIC'
            ? t('leagues.publicHint')
            : t('leagues.privateHint')}
        </Text>
        <Button title={t('common.create')} onPress={handleCreate} loading={saving} />
        <Button title={t('common.cancel')} onPress={() => setShowCreate(false)} variant="ghost" />
      </ModalSheet>

      <ModalSheet visible={showJoin} title={t('leagues.joinModal')} onClose={closeJoin}>
        <Text style={styles.modalHint}>{t('leagues.codeHint')}</Text>
        <Input
          placeholder={t('leagues.inviteCodePlaceholder')}
          value={inviteCode}
          onChangeText={(v) => {
            setInviteCode(v);
            setJoinError(null);
          }}
          autoCapitalize="characters"
        />
        <InlineError message={joinError} />
        <Button title={t('common.join')} onPress={handleJoinByCode} loading={saving} />
        <Button title={t('common.cancel')} onPress={closeJoin} variant="ghost" />
      </ModalSheet>
    </View>
  );
}

const createStyles = (colors: ReturnType<typeof useTheme>['colors']) =>
  StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: spacing.lg },
  actions: { flexDirection: 'row', gap: spacing.sm, marginBottom: spacing.md },
  actionBtn: { flex: 1 },
  sectionTitle: { fontSize: 17, fontWeight: '700', marginTop: spacing.sm, marginBottom: spacing.md, color: colors.text },
  card: {
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: spacing.lg,
    marginBottom: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: spacing.sm },
  cardTitle: { fontSize: 16, fontWeight: '700', flex: 1, color: colors.text },
  cardMeta: { color: colors.textMuted, marginTop: spacing.sm, fontSize: 13 },
  desc: { color: colors.textMuted, marginTop: spacing.xs, fontSize: 13 },
  inviteHintRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.xs, marginTop: spacing.sm },
  inviteHint: { color: colors.primary, fontWeight: '600', fontSize: 13 },
  joinPublicBtn: { marginTop: spacing.md },
  fullTag: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 6, marginTop: spacing.md,
    paddingVertical: 9, borderRadius: radius.md, backgroundColor: colors.background,
  },
  fullTagText: { color: colors.textMuted, fontWeight: '700', fontSize: 13.5 },
  typeHint: { color: colors.textMuted, fontSize: 13, marginBottom: spacing.lg, lineHeight: 18 },
  modalHint: { color: colors.textMuted, marginBottom: spacing.md },
  });
