import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Avatar, Button, EmptyState, LoadingScreen, SegmentedControl } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { FriendRequest } from '../types';

export function FriendRequestsScreen() {
  const { t, dateLocale } = useTranslation();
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
      Alert.alert(t('common.error'), extractError(e));
    }
  };

  const reject = async (id: number) => {
    try {
      await friendService.rejectRequest(id);
      await load();
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    }
  };

  const cancel = async (id: number) => {
    try {
      await friendService.cancelRequest(id);
      await load();
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    }
  };

  if (loading) return <LoadingScreen />;

  const items = tab === 'incoming' ? incoming : outgoing;

  return (
    <View style={styles.container}>
      <View style={styles.tabs}>
        <SegmentedControl
          options={[
            { key: 'incoming' as const, label: t('friends.incomingTab', { count: incoming.length }) },
            { key: 'outgoing' as const, label: t('friends.outgoingTab', { count: outgoing.length }) },
          ]}
          value={tab}
          onChange={setTab}
        />
      </View>
      <ScrollView
        contentContainerStyle={styles.list}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
      >
        {items.length === 0 ? (
          <EmptyState title={t('friends.noRequests')} />
        ) : (
          items.map((req) => (
            <View key={req.id} style={styles.card}>
              <View style={styles.cardHeader}>
                <Avatar name={req.username} size={44} />
                <View style={{ flex: 1 }}>
                  <Text style={styles.name}>{req.displayName ?? req.username}</Text>
                  <Text style={styles.code}>{req.publicUserCode}</Text>
                  <Text style={styles.date}>
                    {new Date(req.createdAt).toLocaleString(dateLocale)}
                  </Text>
                </View>
              </View>
              <View style={styles.actions}>
                {tab === 'incoming' ? (
                  <>
                    <Button title={t('common.accept')} onPress={() => accept(req.id)} size="sm" style={styles.actionBtn} />
                    <Button title={t('common.reject')} onPress={() => reject(req.id)} variant="outline" size="sm" style={styles.actionBtn} />
                  </>
                ) : (
                  <Button title={t('common.cancel')} onPress={() => cancel(req.id)} variant="danger" size="sm" />
                )}
              </View>
            </View>
          ))
        )}
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  tabs: { padding: spacing.lg, paddingBottom: spacing.sm },
  list: { padding: spacing.lg, paddingTop: 0 },
  card: {
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    marginBottom: spacing.sm,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  cardHeader: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  name: { fontWeight: '700', fontSize: 16, color: colors.text },
  code: { color: colors.textMuted, marginTop: 2 },
  date: { fontSize: 11, color: colors.textLight, marginTop: spacing.xs },
  actions: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
  actionBtn: { flex: 1 },
});
