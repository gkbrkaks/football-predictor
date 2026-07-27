import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  Modal,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';
import { useNavigation } from '@react-navigation/native';
import type { CompositeNavigationProp } from '@react-navigation/native';
import type { BottomTabNavigationProp } from '@react-navigation/bottom-tabs';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { LeagueArenaCard } from '../components/LeagueArenaCard';
import { colors } from '../theme/colors';
import { extractError } from '../utils/errors';
import { homeService } from '../services/homeService';
import { leagueService } from '../services/leagueService';
import { notificationService } from '../services/notificationService';
import type { CouponContext, HomeSummary } from '../types';
import type { RootStackParamList } from '../navigation/types';

type Nav = CompositeNavigationProp<
  BottomTabNavigationProp<{ Home: undefined }>,
  NativeStackNavigationProp<RootStackParamList>
>;

export function HomeScreen() {
  const navigation = useNavigation<Nav>();
  const [summary, setSummary] = useState<HomeSummary | null>(null);
  const [unread, setUnread] = useState(0);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [joinModal, setJoinModal] = useState<'PRIVATE' | 'PUBLIC' | null>(null);
  const [createModal, setCreateModal] = useState(false);
  const [inviteCode, setInviteCode] = useState('');
  const [leagueName, setLeagueName] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const load = useCallback(async () => {
    try {
      const [summaryRes, unreadRes] = await Promise.all([
        homeService.getSummary(),
        notificationService.unreadCount().catch(() => ({ data: { count: 0 } })),
      ]);
      setSummary(summaryRes.data);
      setUnread(unreadRes.data.count);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    load();
    const interval = setInterval(load, 15000);
    return () => clearInterval(interval);
  }, [load]);

  const openCoupon = (context: CouponContext, leagueId?: number, leagueName?: string) => {
    navigation.navigate('CouponMatches', {
      context,
      leagueId,
      leagueName: leagueName ?? 'Global Lig',
    });
  };

  const openLeagueDetail = (leagueId?: number) => {
    if (leagueId) {
      navigation.navigate('LeagueDetail', { leagueId });
    }
  };

  const openPublicList = () => {
    navigation.getParent()?.navigate('LeaguesTab');
  };

  const handleCreatePrivate = async () => {
    if (!leagueName.trim()) {
      Alert.alert('Hata', 'Lig adı gir');
      return;
    }
    setSubmitting(true);
    try {
      await leagueService.createPrivate(leagueName.trim());
      setCreateModal(false);
      setLeagueName('');
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  const handleJoinPrivate = async () => {
    if (!inviteCode.trim()) {
      Alert.alert('Hata', 'Davet kodu gir');
      return;
    }
    setSubmitting(true);
    try {
      await leagueService.joinPrivate(inviteCode.trim().toUpperCase());
      setJoinModal(null);
      setInviteCode('');
      await load();
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading || !summary) {
    return (
      <View style={styles.centered}>
        <ActivityIndicator size="large" color={colors.primary} />
      </View>
    );
  }

  const { global, privateLeague, publicLeague } = summary;

  return (
    <>
      <ScrollView
        style={styles.container}
        contentContainerStyle={styles.content}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={() => {
              setRefreshing(true);
              load();
            }}
          />
        }
      >
        <View style={styles.header}>
          <Text style={styles.greeting}>Oyun Alanları</Text>
          <TouchableOpacity onPress={() => navigation.navigate('Notifications')}>
            <Text style={styles.notif}>🔔{unread > 0 ? ` ${unread}` : ''}</Text>
          </TouchableOpacity>
        </View>

        <Text style={styles.subtitle}>
          Her alanın kredisi bağımsızdır. Kupon yaparken doğru alanı seç.
        </Text>

        <LeagueArenaCard
          card={global}
          title="Global Lig"
          accent={colors.primary}
          onPress={() => openLeagueDetail(global.leagueId)}
          onCoupon={() => openCoupon('GLOBAL', global.leagueId, global.leagueName)}
        />

        <LeagueArenaCard
          card={privateLeague}
          title="Özel Lig"
          accent="#6a1b9a"
          onPress={() =>
            privateLeague.joined
              ? openLeagueDetail(privateLeague.leagueId)
              : setJoinModal('PRIVATE')
          }
          onCreate={() => setCreateModal(true)}
          onJoin={() => setJoinModal('PRIVATE')}
          onCoupon={
            privateLeague.joined
              ? () =>
                  openCoupon('PRIVATE_LEAGUE', privateLeague.leagueId, privateLeague.leagueName)
              : undefined
          }
        />

        <LeagueArenaCard
          card={publicLeague}
          title="Açık Lig"
          accent="#1565c0"
          onPress={() =>
            publicLeague.joined
              ? openLeagueDetail(publicLeague.leagueId)
              : openPublicList()
          }
          onJoin={openPublicList}
          onCoupon={
            publicLeague.joined
              ? () => openCoupon('PUBLIC_LEAGUE', publicLeague.leagueId, publicLeague.leagueName)
              : undefined
          }
        />
      </ScrollView>

      <Modal visible={createModal} transparent animationType="slide">
        <View style={styles.modalOverlay}>
          <View style={styles.modalBox}>
            <Text style={styles.modalTitle}>Özel Lig Oluştur</Text>
            <TextInput
              style={styles.input}
              placeholder="Lig adı"
              value={leagueName}
              onChangeText={setLeagueName}
            />
            <TouchableOpacity style={styles.modalBtn} onPress={handleCreatePrivate} disabled={submitting}>
              <Text style={styles.modalBtnText}>{submitting ? '...' : 'Oluştur'}</Text>
            </TouchableOpacity>
            <TouchableOpacity onPress={() => setCreateModal(false)}>
              <Text style={styles.cancel}>İptal</Text>
            </TouchableOpacity>
          </View>
        </View>
      </Modal>

      <Modal visible={joinModal === 'PRIVATE'} transparent animationType="slide">
        <View style={styles.modalOverlay}>
          <View style={styles.modalBox}>
            <Text style={styles.modalTitle}>Davet Kodu ile Katıl</Text>
            <TextInput
              style={styles.input}
              placeholder="Davet kodu"
              autoCapitalize="characters"
              value={inviteCode}
              onChangeText={setInviteCode}
            />
            <TouchableOpacity style={styles.modalBtn} onPress={handleJoinPrivate} disabled={submitting}>
              <Text style={styles.modalBtnText}>{submitting ? '...' : 'Katıl'}</Text>
            </TouchableOpacity>
            <TouchableOpacity onPress={() => setJoinModal(null)}>
              <Text style={styles.cancel}>İptal</Text>
            </TouchableOpacity>
          </View>
        </View>
      </Modal>
    </>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: 16, paddingBottom: 32 },
  centered: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  header: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8 },
  greeting: { fontSize: 24, fontWeight: '700', color: colors.text },
  notif: { fontSize: 20 },
  subtitle: { color: colors.textMuted, marginBottom: 16, lineHeight: 20 },
  modalOverlay: {
    flex: 1,
    backgroundColor: 'rgba(0,0,0,0.4)',
    justifyContent: 'center',
    padding: 24,
  },
  modalBox: { backgroundColor: '#fff', borderRadius: 12, padding: 20 },
  modalTitle: { fontSize: 18, fontWeight: '700', marginBottom: 12 },
  input: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    padding: 12,
    marginBottom: 12,
  },
  modalBtn: {
    backgroundColor: colors.primary,
    padding: 14,
    borderRadius: 8,
    alignItems: 'center',
  },
  modalBtnText: { color: '#fff', fontWeight: '700' },
  cancel: { textAlign: 'center', marginTop: 12, color: colors.textMuted },
});
