import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { Avatar, Button, EmptyState, LoadingScreen, SearchField } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { Friend } from '../types';
import type { RootStackParamList } from '../navigation/types';
import { PremiumBadge } from '../components/PremiumBadge';

export function FriendsScreen() {
  const { t } = useTranslation();
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const [friends, setFriends] = useState<Friend[]>([]);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const { data } = await friendService.list(query.trim() || undefined);
      setFriends(data);
    } finally {
      setLoading(false);
    }
  }, [query]);

  useEffect(() => {
    const timer = setTimeout(load, query ? 300 : 0);
    return () => clearTimeout(timer);
  }, [load, query]);

  const removeFriend = (friend: Friend) => {
    Alert.alert(
      t('friends.removeFriend'),
      t('friends.removeConfirm', { username: friend.username }),
      [
        { text: t('common.cancel'), style: 'cancel' },
        {
          text: t('common.remove'),
          style: 'destructive',
          onPress: async () => {
            try {
              await friendService.removeFriend(friend.userId);
              await load();
            } catch (e) {
              Alert.alert(t('common.error'), extractError(e));
            }
          },
        },
      ]
    );
  };

  if (loading && friends.length === 0) return <LoadingScreen />;

  return (
    <View style={styles.container}>
      <SearchField
        style={styles.input}
        placeholder={t('friends.searchFriends')}
        value={query}
        onChangeText={setQuery}
      />
      <FlatList
        data={friends}
        keyExtractor={(f) => String(f.userId)}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
        ListEmptyComponent={<EmptyState title={t('friends.noFriends')} />}
        contentContainerStyle={friends.length === 0 ? styles.emptyList : styles.list}
        renderItem={({ item }) => (
          <View style={styles.card}>
            <TouchableOpacity
              style={styles.row}
              onPress={() => navigation.navigate('FriendProfile', { userId: item.userId })}
            >
              <Avatar name={item.username} size={44} />
              <View style={{ flex: 1 }}>
                <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
                  <Text style={styles.name} numberOfLines={1}>{item.displayName ?? item.username}</Text>
                  {item.premium && <PremiumBadge size={12} />}
                </View>
                <Text style={styles.code}>{item.publicUserCode}</Text>
              </View>
            </TouchableOpacity>
            <View style={styles.actions}>
              <Button
                title={t('friends.inviteToLeague')}
                onPress={() =>
                  navigation.navigate('LeagueInviteFriends', {
                    preselectedFriendId: item.userId,
                  })
                }
                size="sm"
                style={styles.actionBtn}
              />
              <Button
                title={t('common.remove')}
                onPress={() => removeFriend(item)}
                variant="outline"
                size="sm"
                fullWidth={false}
              />
            </View>
          </View>
        )}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  input: { margin: spacing.lg, marginBottom: spacing.sm },
  list: { paddingBottom: spacing.xxl },
  emptyList: { flexGrow: 1 },
  card: {
    marginHorizontal: spacing.lg,
    marginBottom: spacing.sm,
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  name: { fontWeight: '700', fontSize: 15, color: colors.text },
  code: { color: colors.textMuted, fontSize: 12, marginTop: 2 },
  actions: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
  actionBtn: { flex: 1 },
});
