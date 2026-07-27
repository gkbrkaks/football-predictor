import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { UserSearchResult } from '../types';

export function AddFriendScreen() {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<UserSearchResult[]>([]);
  const [suggestions, setSuggestions] = useState<UserSearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  const [searching, setSearching] = useState(false);

  const loadSuggestions = useCallback(async () => {
    try {
      const { data } = await friendService.suggestions();
      setSuggestions(data);
    } catch {
      setSuggestions([]);
    }
  }, []);

  useEffect(() => {
    loadSuggestions();
  }, [loadSuggestions]);

  const search = async () => {
    if (!query.trim()) return;
    setSearching(true);
    try {
      const { data } = await friendService.searchUsers(query.trim());
      setResults(data);
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSearching(false);
    }
  };

  const sendRequest = async (user: UserSearchResult) => {
    setLoading(true);
    try {
      await friendService.sendRequest({ userId: user.id });
      Alert.alert('Gönderildi', `${user.username} kullanıcısına istek gönderildi.`);
      await search();
      await loadSuggestions();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setLoading(false);
    }
  };

  const renderUser = (user: UserSearchResult) => (
    <View style={styles.card} key={user.id}>
      <View style={styles.row}>
        <View style={styles.avatar}>
          <Text style={styles.avatarText}>{user.username.charAt(0).toUpperCase()}</Text>
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.name}>{user.displayName ?? user.username}</Text>
          <Text style={styles.code}>{user.publicUserCode}</Text>
        </View>
        {user.friend ? (
          <Text style={styles.status}>Arkadaş</Text>
        ) : user.pendingOutgoing ? (
          <Text style={styles.status}>Bekliyor</Text>
        ) : user.pendingIncoming ? (
          <Text style={styles.status}>Gelen istek</Text>
        ) : user.blocked ? (
          <Text style={styles.statusMuted}>Engelli</Text>
        ) : (
          <TouchableOpacity
            style={styles.btn}
            disabled={loading}
            onPress={() => sendRequest(user)}
          >
            <Text style={styles.btnText}>Ekle</Text>
          </TouchableOpacity>
        )}
      </View>
    </View>
  );

  return (
    <View style={styles.container}>
      <View style={styles.searchRow}>
        <TextInput
          style={styles.input}
          placeholder="Kullanıcı adı veya kod (GP-123456)"
          placeholderTextColor={colors.textLight}
          value={query}
          onChangeText={setQuery}
          autoCapitalize="characters"
          onSubmitEditing={search}
        />
        <TouchableOpacity style={styles.searchBtn} onPress={search} disabled={searching}>
          {searching ? (
            <ActivityIndicator color="#fff" size="small" />
          ) : (
            <Text style={styles.searchBtnText}>Ara</Text>
          )}
        </TouchableOpacity>
      </View>

      {results.length > 0 ? (
        <FlatList
          data={results}
          keyExtractor={(u) => String(u.id)}
          renderItem={({ item }) => renderUser(item)}
          contentContainerStyle={styles.list}
        />
      ) : (
        <View style={styles.list}>
          <Text style={styles.section}>Önerilen arkadaşlar</Text>
          {suggestions.length === 0 ? (
            <Text style={styles.empty}>Henüz öneri yok.</Text>
          ) : (
            suggestions.map(renderUser)
          )}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  searchRow: { flexDirection: 'row', padding: 16, gap: 8 },
  input: {
    flex: 1,
    backgroundColor: colors.card,
    borderRadius: 10,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderWidth: 1,
    borderColor: colors.border,
    color: colors.text,
  },
  searchBtn: {
    backgroundColor: colors.primary,
    borderRadius: 10,
    paddingHorizontal: 16,
    justifyContent: 'center',
  },
  searchBtnText: { color: '#fff', fontWeight: '700' },
  list: { paddingHorizontal: 16, paddingBottom: 24 },
  section: { fontSize: 16, fontWeight: '700', marginBottom: 12 },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 20 },
  card: {
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    marginBottom: 8,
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
  btn: {
    backgroundColor: colors.primary,
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: 8,
  },
  btnText: { color: '#fff', fontWeight: '600', fontSize: 13 },
  status: { color: colors.success, fontWeight: '600', fontSize: 13 },
  statusMuted: { color: colors.textMuted, fontSize: 13 },
});
