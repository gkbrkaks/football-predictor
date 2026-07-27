import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { colors } from '../theme/colors';
import { notificationService } from '../services/notificationService';
import type { Notification } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function NotificationsScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const [items, setItems] = useState<Notification[]>([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const { data } = await notificationService.list();
      setItems(data);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const openNotification = async (item: Notification) => {
    if (!item.read) {
      await notificationService.markRead(item.id);
      await load();
    }
    if (item.type === 'FRIEND_REQUEST') {
      navigation.navigate('FriendRequests');
    } else if (item.type === 'LEAGUE_INVITATION') {
      navigation.navigate('IncomingLeagueInvitations');
    }
  };

  const markAllRead = async () => {
    await notificationService.markAllRead();
    await load();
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
      {items.some((n) => !n.read) && (
        <TouchableOpacity style={styles.markAll} onPress={markAllRead}>
          <Text style={styles.markAllText}>Tümünü okundu işaretle</Text>
        </TouchableOpacity>
      )}
      <FlatList
        data={items}
        keyExtractor={(n) => String(n.id)}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
        ListEmptyComponent={
          <Text style={styles.empty}>Bildirim yok.</Text>
        }
        renderItem={({ item }) => (
          <TouchableOpacity
            style={[styles.card, !item.read && styles.unread]}
            onPress={() => openNotification(item)}
          >
            <View style={styles.cardHeader}>
              <Text style={styles.type}>{typeLabel(item.type)}</Text>
              <Text style={styles.date}>
                {new Date(item.createdAt).toLocaleString('tr-TR')}
              </Text>
            </View>
            <Text style={styles.title}>{item.title}</Text>
            {item.body ? <Text style={styles.body}>{item.body}</Text> : null}
          </TouchableOpacity>
        )}
      />
    </View>
  );
}

function typeLabel(type: string): string {
  const map: Record<string, string> = {
    MATCH_RESULT: 'Maç Sonucu',
    LEAGUE_INVITE: 'Lig',
    LEAGUE_INVITATION: 'Lig Daveti',
    LEAGUE_INVITATION_ACCEPTED: 'Davet Kabul',
    LEAGUE_INVITATION_REJECTED: 'Davet Red',
    ACHIEVEMENT: 'Başarım',
    FRIEND_REQUEST: 'Arkadaş İsteği',
    FRIEND_ACCEPTED: 'Arkadaş Kabul',
    WEEKLY_BONUS: 'Bonus',
    SEASON_REWARD: 'Ödül',
    SYSTEM: 'Sistem',
  };
  return map[type] ?? type;
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  markAll: { padding: 12, alignItems: 'flex-end' },
  markAllText: { color: colors.primary, fontWeight: '600' },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 40 },
  card: {
    marginHorizontal: 16,
    marginBottom: 8,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    borderWidth: 1,
    borderColor: colors.border,
  },
  unread: { borderColor: colors.primary, borderLeftWidth: 4 },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 6 },
  type: { fontSize: 11, fontWeight: '700', color: colors.primary },
  date: { fontSize: 11, color: colors.textLight },
  title: { fontWeight: '700', fontSize: 15 },
  body: { color: colors.textMuted, marginTop: 4, lineHeight: 20 },
});
