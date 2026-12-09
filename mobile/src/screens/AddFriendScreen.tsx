import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Avatar, Badge, Button, EmptyState, SearchField } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { extractError } from '../utils/errors';
import { friendService } from '../services/friendService';
import type { UserSearchResult } from '../types';
import Ionicons from '@expo/vector-icons/Ionicons';
import { TouchableOpacity } from 'react-native';
import { profileService } from '../services/profileService';
import { shareApp } from '../utils/shareApp';

export function AddFriendScreen() {
  const { t } = useTranslation();
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<UserSearchResult[]>([]);
  const [suggestions, setSuggestions] = useState<UserSearchResult[]>([]);
  const [loading, setLoading] = useState(false);
  const [searching, setSearching] = useState(false);
  const [myCode, setMyCode] = useState<string | null>(null);

  useEffect(() => {
    profileService.getMe().then(({ data }) => setMyCode(data.publicUserCode)).catch(() => undefined);
  }, []);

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
      <View style={styles.invite}>
        <View style={styles.inviteIcon}>
          <Ionicons name="share-social" size={22} color={colors.hero} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.inviteTitle}>{t('share.cardTitle')}</Text>
          <Text style={styles.inviteText}>{t('share.cardText')}</Text>
          {myCode ? <Text style={styles.inviteCode}>{myCode}</Text> : null}
        </View>
      </View>
      <TouchableOpacity style={styles.inviteBtn} onPress={() => shareApp(t, myCode)} activeOpacity={0.85}>
        <Ionicons name="paper-plane" size={17} color={colors.onSelection} />
        <Text style={styles.inviteBtnText}>{t('share.button')}</Text>
      </TouchableOpacity>

      <View style={styles.searchBlock}>
        <Text style={styles.searchTitle}>{t('friends.searchTitle')}</Text>
        <View style={styles.searchRow}>
          <SearchField
            style={{ flex: 1 }}
            placeholder={t('friends.searchPlaceholder')}
            value={query}
            onChangeText={(v) => {
              setQuery(v);
              if (!v.trim()) setResults([]);
            }}
            onSubmit={search}
          />
          <Button
            title={t('common.search')}
            onPress={search}
            loading={searching}
            disabled={!query.trim()}
            fullWidth={false}
            style={styles.searchBtn}
          />
        </View>
        <Text style={styles.searchHint}>{t('friends.searchHint')}</Text>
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
  invite: {
    flexDirection: 'row', gap: spacing.md, marginHorizontal: spacing.lg, marginTop: spacing.lg,
    padding: spacing.lg, paddingBottom: spacing.md, borderTopLeftRadius: radius.lg, borderTopRightRadius: radius.lg,
    backgroundColor: colors.hero,
  },
  inviteIcon: {
    width: 44, height: 44, borderRadius: 22, backgroundColor: colors.selection,
    alignItems: 'center', justifyContent: 'center',
  },
  inviteTitle: { color: colors.onHero, fontSize: 16, fontWeight: '800' },
  inviteText: { color: colors.onHeroMuted, fontSize: 13, marginTop: 2, lineHeight: 18 },
  inviteCode: { color: colors.selection, fontSize: 15, fontWeight: '800', marginTop: spacing.sm, letterSpacing: 1 },
  inviteBtn: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 8,
    marginHorizontal: spacing.lg, paddingVertical: 13, borderBottomLeftRadius: radius.lg, borderBottomRightRadius: radius.lg,
    backgroundColor: colors.selection,
  },
  inviteBtnText: { color: colors.onSelection, fontWeight: '800', fontSize: 15 },
  searchBlock: { padding: spacing.lg, paddingBottom: spacing.md },
  searchTitle: { fontSize: 16, fontWeight: '700', color: colors.text, marginBottom: spacing.sm },
  searchRow: { flexDirection: 'row', gap: spacing.sm, alignItems: 'center' },
  searchBtn: { marginTop: 0, minWidth: 76, height: 50, justifyContent: 'center' },
  searchHint: { fontSize: 12.5, color: colors.textSecondary, marginTop: 6 },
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
