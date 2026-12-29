import { useCallback, useEffect, useState } from 'react';
import { setAppBadgeCount, syncAppBadge } from '../push/badge';
import { FlatList, RefreshControl, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import Ionicons from '@expo/vector-icons/Ionicons';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { notificationService } from '../services/notificationService';
import type { Notification } from '../types';
import type { RootStackParamList } from '../navigation/types';
import { EmptyState, LoadingScreen } from '../components/ui';

const TYPE_ICONS: Record<string, keyof typeof Ionicons.glyphMap> = {
  MATCH_RESULT: 'football',
  LEAGUE_INVITE: 'trophy',
  LEAGUE_INVITATION: 'mail',
  LEAGUE_INVITATION_ACCEPTED: 'checkmark-circle',
  LEAGUE_INVITATION_REJECTED: 'close-circle',
  ACHIEVEMENT: 'ribbon',
  FRIEND_REQUEST: 'person-add',
  FRIEND_ACCEPTED: 'people',
  WEEKLY_BONUS: 'gift',
  SEASON_REWARD: 'medal',
  SYSTEM: 'information-circle',
  FOLLOWED_COUPON: 'star',
};

export function NotificationsScreen() {
  const { t, dateLocale } = useTranslation();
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

  useEffect(() => { load(); }, [load]);

  const openNotification = async (item: Notification) => {
    if (!item.read) {
      await notificationService.markRead(item.id);
      await load();
      syncAppBadge();
    }
    if (item.type === 'FRIEND_REQUEST') navigation.navigate('FriendRequests');
    else if (item.type === 'LEAGUE_INVITATION') navigation.navigate('IncomingLeagueInvitations');
    else if (item.type === 'FOLLOWED_COUPON') {
      try {
        const data = item.dataJson ? JSON.parse(item.dataJson) : null;
        if (data?.userId) navigation.navigate('FriendCoupons', { userId: Number(data.userId), username: data.username ?? '' });
      } catch {
        // ignore malformed data
      }
    }
  };

  const markAllRead = async () => {
    await notificationService.markAllRead();
    await load();
    setAppBadgeCount(0);
  };

  const typeLabel = (type: string): string => {
    const map: Record<string, string> = {
      MATCH_RESULT: t('notifications.typeMatch'),
      LEAGUE_INVITE: t('notifications.typeLeague'),
      LEAGUE_INVITATION: t('notifications.typeInvite'),
      LEAGUE_INVITATION_ACCEPTED: t('notifications.typeAccept'),
      LEAGUE_INVITATION_REJECTED: t('notifications.typeReject'),
      ACHIEVEMENT: t('notifications.typeAchievement'),
      FRIEND_REQUEST: t('notifications.typeFriend'),
      FRIEND_ACCEPTED: t('notifications.typeFriend'),
      WEEKLY_BONUS: t('notifications.typeBonus'),
      SEASON_REWARD: t('notifications.typeReward'),
      SYSTEM: t('notifications.typeSystem'),
      CREDIT_REFILL: t('notifications.typeCredit'),
      LEAGUE_OWNERSHIP: t('notifications.typeLeague'),
      FOLLOWED_COUPON: t('notifications.typeFollow'),
    };
    return map[type] ?? type;
  };

  if (loading) return <LoadingScreen />;

  return (
    <View style={styles.container}>
      {items.some((n) => !n.read) && (
        <TouchableOpacity style={styles.markAll} onPress={markAllRead}>
          <Ionicons name="checkmark-done" size={16} color={colors.primary} />
          <Text style={styles.markAllText}>{t('notifications.markAllRead')}</Text>
        </TouchableOpacity>
      )}
      <FlatList
        data={items}
        keyExtractor={(n) => String(n.id)}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
        ListEmptyComponent={
          <EmptyState title={t('notifications.empty')} subtitle={t('notifications.emptyHint')} />
        }
        contentContainerStyle={items.length === 0 ? styles.emptyList : undefined}
        renderItem={({ item }) => {
          const icon = TYPE_ICONS[item.type] ?? 'notifications';
          return (
            <TouchableOpacity
              style={[styles.card, !item.read && styles.unread]}
              onPress={() => openNotification(item)}
              activeOpacity={0.85}
            >
              <View style={[styles.iconWrap, !item.read && styles.iconWrapUnread]}>
                <Ionicons name={icon} size={20} color={!item.read ? colors.primary : colors.textLight} />
              </View>
              <View style={{ flex: 1 }}>
                <View style={styles.cardHeader}>
                  <Text style={styles.type}>{typeLabel(item.type)}</Text>
                  <Text style={styles.date}>
                    {new Date(item.createdAt).toLocaleString(dateLocale, {
                      day: 'numeric',
                      month: 'short',
                      hour: '2-digit',
                      minute: '2-digit',
                    })}
                  </Text>
                </View>
                <Text style={styles.title}>{item.title}</Text>
                {item.body ? <Text style={styles.body} numberOfLines={2}>{item.body}</Text> : null}
              </View>
              {!item.read && <View style={styles.dot} />}
            </TouchableOpacity>
          );
        }}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  markAll: { flexDirection: 'row', alignItems: 'center', justifyContent: 'flex-end', gap: 6, padding: spacing.md },
  markAllText: { color: colors.primary, fontWeight: '600', fontSize: 14 },
  emptyList: { flexGrow: 1 },
  card: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: spacing.md,
    marginHorizontal: spacing.lg,
    marginBottom: spacing.sm,
    backgroundColor: colors.card,
    borderRadius: radius.lg,
    padding: spacing.lg,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  unread: { borderColor: colors.primarySoft, backgroundColor: colors.primaryMuted },
  iconWrap: {
    width: 40, height: 40, borderRadius: radius.md,
    backgroundColor: colors.background, alignItems: 'center', justifyContent: 'center',
  },
  iconWrapUnread: { backgroundColor: colors.primarySoft },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', marginBottom: 4 },
  type: { fontSize: 11, fontWeight: '700', color: colors.primary, textTransform: 'uppercase', letterSpacing: 0.5 },
  date: { fontSize: 11, color: colors.textLight },
  title: { fontWeight: '700', fontSize: 15, color: colors.text },
  body: { color: colors.textSecondary, marginTop: 4, lineHeight: 20, fontSize: 14 },
  dot: { width: 8, height: 8, borderRadius: 4, backgroundColor: colors.primary, marginTop: 6 },
});
