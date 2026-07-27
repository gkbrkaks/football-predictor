import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { Friend } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function FriendsScreen() {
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
      'Arkadaşlıktan çık',
      `${friend.username} arkadaşlıktan çıkarılsın mı?`,
      [
        { text: 'Vazgeç', style: 'cancel' },
        {
          text: 'Çıkar',
          style: 'destructive',
          onPress: async () => {
            try {
              await friendService.removeFriend(friend.userId);
              await load();
            } catch (e) {
              Alert.alert('Hata', extractError(e));
            }
          },
        },
      ]
    );
  };

  if (loading && friends.length === 0) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <TextInput
        style={styles.input}
        placeholder="Arkadaş ara..."
        placeholderTextColor={colors.textLight}
        value={query}
        onChangeText={setQuery}
      />
      <FlatList
        data={friends}
        keyExtractor={(f) => String(f.userId)}
        refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
        ListEmptyComponent={<Text style={styles.empty}>Henüz arkadaşın yok.</Text>}
        renderItem={({ item }) => (
          <View style={styles.card}>
            <TouchableOpacity
              style={styles.row}
              onPress={() => navigation.navigate('FriendProfile', { userId: item.userId })}
            >
              <View style={styles.avatar}>
                <Text style={styles.avatarText}>{item.username.charAt(0).toUpperCase()}</Text>
              </View>
              <View style={{ flex: 1 }}>
                <Text style={styles.name}>{item.displayName ?? item.username}</Text>
                <Text style={styles.code}>{item.publicUserCode}</Text>
              </View>
            </TouchableOpacity>
            <View style={styles.actions}>
              <TouchableOpacity
                style={styles.inviteBtn}
                onPress={() =>
                  navigation.navigate('LeagueInviteFriends', {
                    preselectedFriendId: item.userId,
                  })
                }
              >
                <Text style={styles.inviteText}>Lige davet</Text>
              </TouchableOpacity>
              <TouchableOpacity style={styles.removeBtn} onPress={() => removeFriend(item)}>
                <Text style={styles.removeText}>Çıkar</Text>
              </TouchableOpacity>
            </View>
          </View>
        )}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  input: {
    margin: 16,
    marginBottom: 8,
    backgroundColor: colors.card,
    borderRadius: 10,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderWidth: 1,
    borderColor: colors.border,
    color: colors.text,
  },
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
  row: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  avatar: {
    width: 44,
    height: 44,
    borderRadius: 22,
    backgroundColor: colors.primary,
    alignItems: 'center',
    justifyContent: 'center',
  },
  avatarText: { color: '#fff', fontWeight: '700', fontSize: 18 },
  name: { fontWeight: '700', fontSize: 15 },
  code: { color: colors.textMuted, fontSize: 12, marginTop: 2 },
  actions: { flexDirection: 'row', gap: 8, marginTop: 12 },
  inviteBtn: {
    flex: 1,
    backgroundColor: colors.primary,
    borderRadius: 8,
    padding: 8,
    alignItems: 'center',
  },
  inviteText: { color: '#fff', fontWeight: '600', fontSize: 13 },
  removeBtn: {
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: colors.border,
  },
  removeText: { color: colors.danger, fontWeight: '600', fontSize: 13 },
});
