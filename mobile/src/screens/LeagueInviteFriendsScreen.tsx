import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useRoute } from '@react-navigation/native';
import type { RouteProp } from '@react-navigation/native';
import { Avatar, Button, EmptyState, LoadingScreen } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import { leagueService } from '../services/leagueService';
import { leagueInvitationService } from '../services/leagueInvitationService';
import type { Friend, League } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function LeagueInviteFriendsScreen() {
  const { t } = useTranslation();
  const route = useRoute<RouteProp<RootStackParamList, 'LeagueInviteFriends'>>();
  const { leagueId: initialLeagueId, leagueName: initialLeagueName, preselectedFriendId } =
    route.params;

  const [leagueId, setLeagueId] = useState<number | undefined>(initialLeagueId);
  const [leagueName, setLeagueName] = useState(initialLeagueName ?? '');
  const [myLeagues, setMyLeagues] = useState<League[]>([]);
  const [friends, setFriends] = useState<Friend[]>([]);
  const [selected, setSelected] = useState<Set<number>>(
    preselectedFriendId ? new Set([preselectedFriendId]) : new Set()
  );
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);

  const load = useCallback(async () => {
    try {
      const [friendsRes, leaguesRes] = await Promise.all([
        friendService.list(),
        leagueService.list(),
      ]);
      setFriends(friendsRes.data);
      const invitable = leaguesRes.data.filter(
        (l) =>
          l.leagueType !== 'GLOBAL' &&
          (l.myRole === 'OWNER' || l.myRole === 'ADMIN')
      );
      setMyLeagues(invitable);
      if (!leagueId && invitable.length === 1) {
        setLeagueId(invitable[0].id);
        setLeagueName(invitable[0].name);
      }
    } finally {
      setLoading(false);
    }
  }, [leagueId]);

  useEffect(() => {
    load();
  }, [load]);

  const toggle = (userId: number) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(userId)) next.delete(userId);
      else next.add(userId);
      return next;
    });
  };

  const send = async () => {
    if (!leagueId) {
      Alert.alert(t('common.error'), t('leagueInvite.selectLeagueError'));
      return;
    }
    if (selected.size === 0) {
      Alert.alert(t('common.error'), t('leagueInvite.selectFriendError'));
      return;
    }
    setSending(true);
    try {
      await leagueInvitationService.send(leagueId, Array.from(selected));
      Alert.alert(t('common.sent'), t('leagueInvite.sentCount', { count: selected.size }));
      setSelected(new Set());
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSending(false);
    }
  };

  if (loading) return <LoadingScreen />;

  return (
    <View style={styles.container}>
      {!initialLeagueId && myLeagues.length > 1 && (
        <View style={styles.leaguePicker}>
          <Text style={styles.label}>{t('leagueInvite.selectLeague')}</Text>
          {myLeagues.map((l) => (
            <TouchableOpacity
              key={l.id}
              style={[styles.leagueOption, leagueId === l.id && styles.leagueSelected]}
              onPress={() => {
                setLeagueId(l.id);
                setLeagueName(l.name);
              }}
            >
              <Text style={[styles.leagueOptionText, leagueId === l.id && styles.leagueOptionTextActive]}>
                {l.name}
              </Text>
            </TouchableOpacity>
          ))}
        </View>
      )}
      {leagueName ? <Text style={styles.title}>{t('leagueInvite.inviteTitle', { name: leagueName })}</Text> : null}

      <FlatList
        data={friends}
        keyExtractor={(f) => String(f.userId)}
        ListEmptyComponent={<EmptyState title={t('leagueInvite.noFriends')} />}
        contentContainerStyle={friends.length === 0 ? styles.emptyList : undefined}
        renderItem={({ item }) => {
          const isSelected = selected.has(item.userId);
          return (
            <TouchableOpacity
              style={[styles.card, isSelected && styles.cardSelected]}
              onPress={() => toggle(item.userId)}
            >
              <View style={styles.cardRow}>
                <Avatar name={item.username} size={40} />
                <Text style={styles.name}>{item.displayName ?? item.username}</Text>
              </View>
              <Ionicons
                name={isSelected ? 'checkmark-circle' : 'ellipse-outline'}
                size={24}
                color={isSelected ? colors.primary : colors.textLight}
              />
            </TouchableOpacity>
          );
        }}
      />

      <View style={styles.footer}>
        <Button
          title={t('leagueInvite.sendInvites', { count: selected.size })}
          onPress={send}
          loading={sending}
          disabled={selected.size === 0}
        />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  leaguePicker: { padding: spacing.lg, gap: spacing.sm },
  label: { fontWeight: '700', marginBottom: spacing.xs, color: colors.text },
  leagueOption: {
    padding: spacing.md,
    borderRadius: radius.sm,
    backgroundColor: colors.card,
    borderWidth: 1,
    borderColor: colors.border,
  },
  leagueSelected: { borderColor: colors.primary, backgroundColor: colors.primaryMuted },
  leagueOptionText: { fontWeight: '600', color: colors.text },
  leagueOptionTextActive: { color: colors.primary },
  title: { paddingHorizontal: spacing.lg, fontWeight: '700', marginBottom: spacing.sm, color: colors.text },
  emptyList: { flexGrow: 1 },
  card: {
    marginHorizontal: spacing.lg,
    marginBottom: spacing.sm,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  cardSelected: { borderColor: colors.primary },
  cardRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, flex: 1 },
  name: { fontWeight: '600', color: colors.text },
  footer: { padding: spacing.lg },
});
