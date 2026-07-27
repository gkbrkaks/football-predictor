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
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { FriendRequest } from '../types';

export function FriendRequestsScreen() {
  const [incoming, setIncoming] = useState<FriendRequest[]>([]);
  const [outgoing, setOutgoing] = useState<FriendRequest[]>([]);
  const [loading, setLoading] = useState(true);
  const [tab, setTab] = useState<'incoming' | 'outgoing'>('incoming');

  const load = useCallback(async () => {
    try {
      const [inRes, outRes] = await Promise.all([
        friendService.incomingRequests(),
        friendService.outgoingRequests(),
      ]);
      setIncoming(inRes.data);
      setOutgoing(outRes.data);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const accept = async (id: number) => {
    try {
      await friendService.acceptRequest(id);
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    }
  };

  const reject = async (id: number) => {
    try {
      await friendService.rejectRequest(id);
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    }
  };

  const cancel = async (id: number) => {
    try {
      await friendService.cancelRequest(id);
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    }
  };

  if (loading) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  const items = tab === 'incoming' ? incoming : outgoing;

  return (
    <View style={styles.container}>
      <View style={styles.tabs}>
        <TabButton
          label={`Gelen (${incoming.length})`}
          active={tab === 'incoming'}
          onPress={() => setTab('incoming')}
        />
        <TabButton
          label={`Gönderilen (${outgoing.length})`}
          active={tab === 'outgoing'}
          onPress={() => setTab('outgoing')}
        />
      </View>
      <ScrollView
        contentContainerStyle={styles.list}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
      >
        {items.length === 0 ? (
          <Text style={styles.empty}>İstek yok.</Text>
        ) : (
          items.map((req) => (
            <View key={req.id} style={styles.card}>
              <Text style={styles.name}>{req.displayName ?? req.username}</Text>
              <Text style={styles.code}>{req.publicUserCode}</Text>
              <Text style={styles.date}>
                {new Date(req.createdAt).toLocaleString('tr-TR')}
              </Text>
              <View style={styles.actions}>
                {tab === 'incoming' ? (
                  <>
                    <TouchableOpacity style={styles.acceptBtn} onPress={() => accept(req.id)}>
                      <Text style={styles.acceptText}>Kabul</Text>
                    </TouchableOpacity>
                    <TouchableOpacity style={styles.rejectBtn} onPress={() => reject(req.id)}>
                      <Text style={styles.rejectText}>Reddet</Text>
                    </TouchableOpacity>
                  </>
                ) : (
                  <TouchableOpacity style={styles.rejectBtn} onPress={() => cancel(req.id)}>
                    <Text style={styles.rejectText}>İptal</Text>
                  </TouchableOpacity>
                )}
              </View>
            </View>
          ))
        )}
      </ScrollView>
    </View>
  );
}

function TabButton({
  label,
  active,
  onPress,
}: {
  label: string;
  active: boolean;
  onPress: () => void;
}) {
  return (
    <TouchableOpacity
      style={[styles.tab, active && styles.tabActive]}
      onPress={onPress}
    >
      <Text style={[styles.tabText, active && styles.tabTextActive]}>{label}</Text>
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  tabs: { flexDirection: 'row', padding: 16, gap: 8 },
  tab: {
    flex: 1,
    paddingVertical: 10,
    borderRadius: 10,
    backgroundColor: colors.card,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  tabActive: { backgroundColor: colors.primary, borderColor: colors.primary },
  tabText: { fontWeight: '600', color: colors.textMuted },
  tabTextActive: { color: '#fff' },
  list: { padding: 16, paddingTop: 0 },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 40 },
  card: {
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    marginBottom: 8,
    borderWidth: 1,
    borderColor: colors.border,
  },
  name: { fontWeight: '700', fontSize: 16 },
  code: { color: colors.textMuted, marginTop: 2 },
  date: { fontSize: 11, color: colors.textLight, marginTop: 6 },
  actions: { flexDirection: 'row', gap: 8, marginTop: 12 },
  acceptBtn: {
    flex: 1,
    backgroundColor: colors.primary,
    borderRadius: 8,
    padding: 10,
    alignItems: 'center',
  },
  acceptText: { color: '#fff', fontWeight: '700' },
  rejectBtn: {
    flex: 1,
    backgroundColor: colors.card,
    borderRadius: 8,
    padding: 10,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  rejectText: { color: colors.danger, fontWeight: '600' },
});
