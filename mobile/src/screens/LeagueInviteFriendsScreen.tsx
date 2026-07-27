import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useRoute } from '@react-navigation/native';
import type { RouteProp } from '@react-navigation/native';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import { leagueService } from '../services/leagueService';
import { leagueInvitationService } from '../services/leagueInvitationService';
import type { Friend, League } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function LeagueInviteFriendsScreen() {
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
      Alert.alert('Hata', 'Lig seçin.');
      return;
    }
    if (selected.size === 0) {
      Alert.alert('Hata', 'En az bir arkadaş seçin.');
      return;
    }
    setSending(true);
    try {
      await leagueInvitationService.send(leagueId, Array.from(selected));
      Alert.alert('Gönderildi', `${selected.size} davet gönderildi.`);
      setSelected(new Set());
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSending(false);
    }
  };

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <View style={styles.container}>
      {!initialLeagueId && myLeagues.length > 1 && (
        <View style={styles.leaguePicker}>
          <Text style={styles.label}>Lig seç</Text>
          {myLeagues.map((l) => (
            <TouchableOpacity
              key={l.id}
              style={[styles.leagueOption, leagueId === l.id && styles.leagueSelected]}
              onPress={() => {
                setLeagueId(l.id);
                setLeagueName(l.name);
              }}
            >
              <Text style={styles.leagueOptionText}>{l.name}</Text>
            </TouchableOpacity>
          ))}
        </View>
      )}
      {leagueName ? <Text style={styles.title}>{leagueName} — arkadaş davet</Text> : null}

      <FlatList
        data={friends}
        keyExtractor={(f) => String(f.userId)}
        ListEmptyComponent={<Text style={styles.empty}>Davet edilecek arkadaş yok.</Text>}
        renderItem={({ item }) => {
          const isSelected = selected.has(item.userId);
          return (
            <TouchableOpacity
              style={[styles.card, isSelected && styles.cardSelected]}
              onPress={() => toggle(item.userId)}
            >
              <Text style={styles.name}>{item.displayName ?? item.username}</Text>
              <Text style={styles.check}>{isSelected ? '✓' : '○'}</Text>
            </TouchableOpacity>
          );
        }}
      />

      <TouchableOpacity
        style={[styles.sendBtn, (sending || selected.size === 0) && styles.sendDisabled]}
        onPress={send}
        disabled={sending || selected.size === 0}
      >
        <Text style={styles.sendText}>
          {sending ? 'Gönderiliyor...' : `Davet gönder (${selected.size})`}
        </Text>
      </TouchableOpacity>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  leaguePicker: { padding: 16, gap: 8 },
  label: { fontWeight: '700', marginBottom: 4 },
  leagueOption: {
    padding: 12,
    borderRadius: 8,
    backgroundColor: colors.card,
    borderWidth: 1,
    borderColor: colors.border,
  },
  leagueSelected: { borderColor: colors.primary, backgroundColor: 'rgba(46,125,50,0.08)' },
  leagueOptionText: { fontWeight: '600' },
  title: { paddingHorizontal: 16, fontWeight: '700', marginBottom: 8 },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 40 },
  card: {
    marginHorizontal: 16,
    marginBottom: 8,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    borderWidth: 1,
    borderColor: colors.border,
  },
  cardSelected: { borderColor: colors.primary },
  name: { fontWeight: '600' },
  check: { fontSize: 18, color: colors.primary, fontWeight: '700' },
  sendBtn: {
    margin: 16,
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 16,
    alignItems: 'center',
  },
  sendDisabled: { opacity: 0.5 },
  sendText: { color: '#fff', fontWeight: '700', fontSize: 16 },
});
