import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Avatar, Badge, Button, EmptyState, Input } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { UserSearchResult } from '../types';

export function AddFriendScreen() {
  const { t } = useTranslation();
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
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setSearching(false);
    }
  };

  const sendRequest = async (user: UserSearchResult) => {
    setLoading(true);
    try {
      await friendService.sendRequest({ userId: user.id });
      Alert.alert(t('common.sent'), t('friends.requestSent', { username: user.username }));
      await search();
      await loadSuggestions();
    } catch (e) {
      Alert.alert(t('common.error'), extractError(e));
    } finally {
      setLoading(false);
    }
  };

  const renderUser = (user: UserSearchResult) => (
    <View style={styles.card} key={user.id}>
      <View style={styles.row}>
        <Avatar name={user.username} size={44} />
        <View style={{ flex: 1 }}>
          <Text style={styles.name}>{user.displayName ?? user.username}</Text>
          <Text style={styles.code}>{user.publicUserCode}</Text>
        </View>
        {user.friend ? (
          <Badge label={t('friends.friend')} variant="success" />
        ) : user.pendingOutgoing ? (
          <Badge label={t('friends.pending')} variant="warning" />
        ) : user.pendingIncoming ? (
          <Badge label={t('friends.incoming')} variant="accent" />
        ) : user.blocked ? (
          <Badge label={t('friends.blocked')} />
        ) : (
          <Button
            title={t('common.add')}
            onPress={() => sendRequest(user)}
            disabled={loading}
            size="sm"
            fullWidth={false}
          />
        )}
      </View>
    </View>
  );

  return (
    <View style={styles.container}>
      <View style={styles.searchRow}>
        <Input
          style={styles.searchInput}
          placeholder={t('friends.searchPlaceholder')}
          value={query}
          onChangeText={setQuery}
          autoCapitalize="characters"
        />
        <Button
          title={t('common.search')}
          onPress={search}
          loading={searching}
          size="sm"
          fullWidth={false}
          style={styles.searchBtn}
        />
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
          <Text style={styles.section}>{t('friends.suggested')}</Text>
          {suggestions.length === 0 ? (
            <EmptyState title={t('friends.noSuggestions')} />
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
  searchRow: { flexDirection: 'row', padding: spacing.lg, gap: spacing.sm, alignItems: 'flex-start' },
  searchInput: { flex: 1, marginBottom: 0 },
  searchBtn: { marginTop: 0, minWidth: 72 },
  list: { paddingHorizontal: spacing.lg, paddingBottom: spacing.xxl },
  section: { fontSize: 16, fontWeight: '700', marginBottom: spacing.md, color: colors.text },
  card: {
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    marginBottom: spacing.sm,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
  name: { fontWeight: '700', fontSize: 15, color: colors.text },
  code: { color: colors.textMuted, fontSize: 12, marginTop: 2 },
});
