import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  FlatList,
  RefreshControl,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { Badge, Button, EmptyState, LoadingScreen } from '../components/ui';
import { colors, radius, spacing } from '../theme';
import { useTranslation } from '../i18n';
import { usePremiumGate } from '../premium/usePremiumGate';
import { extractError } from '../utils/errors';
import { leagueInvitationService } from '../services/leagueInvitationService';
import type { LeagueInvitation } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function IncomingLeagueInvitationsScreen() {
  const { t, dateLocale } = useTranslation();
  const premiumGate = usePremiumGate();
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();
  const [items, setItems] = useState<LeagueInvitation[]>([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    try {
      const { data } = await leagueInvitationService.incoming();
      setItems(data);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const accept = async (inv: LeagueInvitation) => {
    try {
      const { data } = await leagueInvitationService.accept(inv.id);
      await load();
      navigation.navigate('LeagueDetail', { leagueId: data.leagueId });
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), extractError(e));
    }
  };

  const reject = async (id: number) => {
    try {
      await leagueInvitationService.reject(id);
      await load();
    } catch (e) {
      if (!premiumGate(e)) Alert.alert(t('common.error'), extractError(e));
    }
  };

  if (loading) return <LoadingScreen />;

  return (
    <FlatList
      style={styles.container}
      data={items}
      keyExtractor={(i) => String(i.id)}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} tintColor={colors.primary} />}
      ListEmptyComponent={<EmptyState title={t('leagueInvitations.empty')} />}
      contentContainerStyle={items.length === 0 ? styles.emptyList : styles.list}
      renderItem={({ item }) => (
        <View style={styles.card}>
          <View style={styles.cardHeader}>
            <Text style={styles.leagueName}>{item.leagueName}</Text>
            {item.expired && <Badge label={t('leagueInvitations.expired')} variant="danger" />}
          </View>
          <Text style={styles.inviter}>
            {t('leagueInvitations.invitedBy', {
              name: item.inviterDisplayName ?? item.inviterUsername,
            })}
          </Text>
          {item.leagueDescription ? (
            <Text style={styles.desc}>{item.leagueDescription}</Text>
          ) : null}
          {!item.expired && (
            <Text style={styles.expires}>
              {t('leagueInvitations.expires', {
                date: new Date(item.expiresAt).toLocaleDateString(dateLocale),
              })}
            </Text>
          )}
          {!item.expired && (
            <View style={styles.actions}>
              <Button title={t('common.accept')} onPress={() => accept(item)} size="sm" style={styles.actionBtn} />
              <Button title={t('common.reject')} onPress={() => reject(item.id)} variant="outline" size="sm" style={styles.actionBtn} />
            </View>
          )}
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  list: { paddingBottom: spacing.xxl },
  emptyList: { flexGrow: 1 },
  card: {
    marginHorizontal: spacing.lg,
    marginTop: spacing.md,
    backgroundColor: colors.card,
    borderRadius: radius.md,
    padding: spacing.md,
    borderWidth: 1,
    borderColor: colors.borderLight,
  },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: spacing.sm },
  leagueName: { fontSize: 17, fontWeight: '700', color: colors.text, flex: 1 },
  inviter: { color: colors.textMuted, marginTop: spacing.xs },
  desc: { color: colors.textMuted, marginTop: spacing.sm, fontSize: 13 },
  expires: { fontSize: 11, color: colors.textLight, marginTop: spacing.sm },
  actions: { flexDirection: 'row', gap: spacing.sm, marginTop: spacing.md },
  actionBtn: { flex: 1 },
});
