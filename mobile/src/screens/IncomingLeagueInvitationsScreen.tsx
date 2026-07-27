import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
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
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { leagueInvitationService } from '../services/leagueInvitationService';
import type { LeagueInvitation } from '../types';
import type { RootStackParamList } from '../navigation/types';

export function IncomingLeagueInvitationsScreen() {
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
      Alert.alert('Hata', extractError(e));
    }
  };

  const reject = async (id: number) => {
    try {
      await leagueInvitationService.reject(id);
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

  return (
    <FlatList
      style={styles.container}
      data={items}
      keyExtractor={(i) => String(i.id)}
      refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
      ListEmptyComponent={<Text style={styles.empty}>Gelen lig daveti yok.</Text>}
      renderItem={({ item }) => (
        <View style={styles.card}>
          <Text style={styles.leagueName}>{item.leagueName}</Text>
          <Text style={styles.inviter}>
            {item.inviterDisplayName ?? item.inviterUsername} davet etti
          </Text>
          {item.leagueDescription ? (
            <Text style={styles.desc}>{item.leagueDescription}</Text>
          ) : null}
          <Text style={styles.expires}>
            {item.expired
              ? 'Süresi doldu'
              : `Son: ${new Date(item.expiresAt).toLocaleDateString('tr-TR')}`}
          </Text>
          {!item.expired && (
            <View style={styles.actions}>
              <TouchableOpacity style={styles.acceptBtn} onPress={() => accept(item)}>
                <Text style={styles.acceptText}>Kabul</Text>
              </TouchableOpacity>
              <TouchableOpacity style={styles.rejectBtn} onPress={() => reject(item.id)}>
                <Text style={styles.rejectText}>Reddet</Text>
              </TouchableOpacity>
            </View>
          )}
        </View>
      )}
    />
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  empty: { color: colors.textMuted, textAlign: 'center', marginTop: 40 },
  card: {
    marginHorizontal: 16,
    marginTop: 12,
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 14,
    borderWidth: 1,
    borderColor: colors.border,
  },
  leagueName: { fontSize: 17, fontWeight: '700' },
  inviter: { color: colors.textMuted, marginTop: 4 },
  desc: { color: colors.textMuted, marginTop: 6, fontSize: 13 },
  expires: { fontSize: 11, color: colors.textLight, marginTop: 8 },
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
    borderRadius: 8,
    padding: 10,
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.border,
  },
  rejectText: { color: colors.danger, fontWeight: '600' },
});
