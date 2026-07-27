import { useCallback, useEffect, useState } from 'react';
import {
  ActivityIndicator,
  Alert,
  FlatList,
  Modal,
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
import { leagueService } from '../services/leagueService';
import type { League, LeagueType } from '../types';
import type { LeaguesStackParamList } from '../navigation/types';

export function LeaguesScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<LeaguesStackParamList>>();
  const [myLeagues, setMyLeagues] = useState<League[]>([]);
  const [publicLeagues, setPublicLeagues] = useState<League[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [showJoin, setShowJoin] = useState(false);
  const [newName, setNewName] = useState('');
  const [newType, setNewType] = useState<LeagueType>('PRIVATE');
  const [inviteCode, setInviteCode] = useState('');
  const [saving, setSaving] = useState(false);

  const load = useCallback(async () => {
    try {
      const [mineRes, publicRes] = await Promise.all([
        leagueService.list(),
        leagueService.listPublic(),
      ]);
      setMyLeagues(mineRes.data);
      setPublicLeagues(publicRes.data);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  const handleCreate = async () => {
    if (!newName.trim()) {
      Alert.alert('Hata', 'Lig adı gerekli.');
      return;
    }
    setSaving(true);
    try {
      const { data } = await leagueService.create(newName.trim(), newType);
      setShowCreate(false);
      setNewName('');
      await load();
      if (newType === 'PRIVATE') {
        const root = navigation.getParent()?.getParent();
        root?.navigate('LeagueInviteFriends', {
          leagueId: data.id,
          leagueName: data.name,
        });
      } else {
        Alert.alert(
          'Lig oluşturuldu ✓',
          'Açık ligin diğer kullanıcılar tarafından keşfedilebilir.'
        );
      }
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSaving(false);
    }
  };

  const handleJoinByCode = async () => {
    if (!inviteCode.trim()) {
      Alert.alert('Hata', 'Davet kodu gerekli.');
      return;
    }
    setSaving(true);
    try {
      const { data } = await leagueService.join(inviteCode.trim().toUpperCase());
      setShowJoin(false);
      setInviteCode('');
      await load();
      navigation.navigate('LeagueDetail', { leagueId: data.id });
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSaving(false);
    }
  };

  const handleJoinPublic = async (leagueId: number) => {
    setSaving(true);
    try {
      const { data } = await leagueService.joinPublic(leagueId);
      await load();
      navigation.navigate('LeagueDetail', { leagueId: data.id });
    } catch (e) {
      Alert.alert('Hata', extractError(e));
    } finally {
      setSaving(false);
    }
  };

  const renderLeagueCard = (item: League, showJoin?: boolean) => (
    <View key={item.id} style={styles.card}>
      <TouchableOpacity
        onPress={() => navigation.navigate('LeagueDetail', { leagueId: item.id })}
        disabled={showJoin}
      >
        <View style={styles.cardHeader}>
          <Text style={styles.cardTitle}>{item.name}</Text>
          <View style={[styles.typeBadge, item.leagueType === 'GLOBAL' && styles.globalBadge]}>
            <Text style={styles.typeText}>
              {item.leagueType === 'GLOBAL' ? 'Global' : item.leagueType === 'PUBLIC' ? 'Açık' : 'Özel'}
            </Text>
          </View>
        </View>
        <Text style={styles.cardMeta}>
          {item.memberCount}/{item.maxMembers} üye · {item.season}
        </Text>
        {item.description ? <Text style={styles.desc}>{item.description}</Text> : null}
        {item.myRole === 'OWNER' && item.inviteCode && (
          <Text style={styles.inviteHint}>Davet kodu: {item.inviteCode}</Text>
        )}
      </TouchableOpacity>
      {showJoin && (
        <TouchableOpacity
          style={styles.joinPublicBtn}
          onPress={() => handleJoinPublic(item.id)}
          disabled={saving}
        >
          <Text style={styles.joinPublicText}>{saving ? '...' : 'Katıl'}</Text>
        </TouchableOpacity>
      )}
    </View>
  );

  return (
    <View style={styles.container}>
      <View style={styles.actions}>
        <TouchableOpacity style={styles.actionBtn} onPress={() => setShowCreate(true)}>
          <Text style={styles.actionText}>+ Lig Oluştur</Text>
        </TouchableOpacity>
        <TouchableOpacity style={[styles.actionBtn, styles.joinBtn]} onPress={() => setShowJoin(true)}>
          <Text style={[styles.actionText, styles.joinText]}>Koda Katıl</Text>
        </TouchableOpacity>
      </View>

      {loading ? (
        <ActivityIndicator style={{ marginTop: 24 }} color={colors.primary} />
      ) : (
        <FlatList
          data={[]}
          renderItem={() => null}
          refreshControl={<RefreshControl refreshing={false} onRefresh={load} />}
          ListHeaderComponent={
            <>
              <Text style={styles.sectionTitle}>Liglerim</Text>
              {myLeagues.length === 0 ? (
                <Text style={styles.empty}>Henüz bir lige üye değilsin.</Text>
              ) : (
                myLeagues.map((l) => renderLeagueCard(l))
              )}

              <Text style={styles.sectionTitle}>Açık Ligler</Text>
              {publicLeagues.length === 0 ? (
                <Text style={styles.empty}>Keşfedilecek açık lig yok.</Text>
              ) : (
                publicLeagues.map((l) => renderLeagueCard(l, true))
              )}
            </>
          }
        />
      )}

      <Modal visible={showCreate} transparent animationType="slide">
        <View style={styles.modalOverlay}>
          <View style={styles.modal}>
            <Text style={styles.modalTitle}>Yeni Lig</Text>
            <TextInput
              style={styles.input}
              placeholder="Lig adı"
              value={newName}
              onChangeText={setNewName}
            />
            <View style={styles.typeRow}>
              {(['PRIVATE', 'PUBLIC'] as LeagueType[]).map((t) => (
                <TouchableOpacity
                  key={t}
                  style={[styles.typeBtn, newType === t && styles.typeBtnActive]}
                  onPress={() => setNewType(t)}
                >
                  <Text style={newType === t ? styles.typeBtnTextActive : undefined}>
                    {t === 'PRIVATE' ? 'Özel' : 'Açık'}
                  </Text>
                </TouchableOpacity>
              ))}
            </View>
            <Text style={styles.typeHint}>
              {newType === 'PUBLIC'
                ? 'Açık ligler herkes tarafından görülür ve katılım kodu gerekmez.'
                : 'Özel liglere sadece davet kodu ile katılılır.'}
            </Text>
            <View style={styles.modalActions}>
              <TouchableOpacity onPress={() => setShowCreate(false)}>
                <Text style={styles.cancel}>İptal</Text>
              </TouchableOpacity>
              <TouchableOpacity onPress={handleCreate} disabled={saving}>
                <Text style={styles.confirm}>{saving ? '...' : 'Oluştur'}</Text>
              </TouchableOpacity>
            </View>
          </View>
        </View>
      </Modal>

      <Modal visible={showJoin} transparent animationType="slide">
        <View style={styles.modalOverlay}>
          <View style={styles.modal}>
            <Text style={styles.modalTitle}>Davet Kodu ile Katıl</Text>
            <Text style={styles.modalHint}>Özel ligler için 8 haneli kodu gir.</Text>
            <TextInput
              style={styles.input}
              placeholder="DAVETKOD"
              value={inviteCode}
              onChangeText={setInviteCode}
              autoCapitalize="characters"
              maxLength={8}
            />
            <View style={styles.modalActions}>
              <TouchableOpacity onPress={() => setShowJoin(false)}>
                <Text style={styles.cancel}>İptal</Text>
              </TouchableOpacity>
              <TouchableOpacity onPress={handleJoinByCode} disabled={saving}>
                <Text style={styles.confirm}>{saving ? '...' : 'Katıl'}</Text>
              </TouchableOpacity>
            </View>
          </View>
        </View>
      </Modal>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: 16 },
  actions: { flexDirection: 'row', gap: 8, marginBottom: 12 },
  actionBtn: {
    flex: 1,
    backgroundColor: colors.primary,
    borderRadius: 10,
    padding: 12,
    alignItems: 'center',
  },
  joinBtn: { backgroundColor: colors.card, borderWidth: 1, borderColor: colors.primary },
  actionText: { color: '#fff', fontWeight: '700' },
  joinText: { color: colors.primary },
  sectionTitle: { fontSize: 17, fontWeight: '700', marginTop: 8, marginBottom: 10 },
  empty: { color: colors.textMuted, marginBottom: 16 },
  card: {
    backgroundColor: colors.card,
    borderRadius: 12,
    padding: 16,
    marginBottom: 10,
    borderWidth: 1,
    borderColor: colors.border,
  },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  cardTitle: { fontSize: 16, fontWeight: '700', flex: 1 },
  typeBadge: {
    backgroundColor: '#e3f2fd',
    paddingHorizontal: 8,
    paddingVertical: 4,
    borderRadius: 6,
  },
  globalBadge: { backgroundColor: colors.successBg },
  typeText: { fontSize: 11, fontWeight: '600' },
  cardMeta: { color: colors.textMuted, marginTop: 6, fontSize: 13 },
  desc: { color: colors.textMuted, marginTop: 4, fontSize: 13 },
  inviteHint: { color: colors.primary, marginTop: 6, fontWeight: '600', fontSize: 13 },
  joinPublicBtn: {
    marginTop: 12,
    backgroundColor: colors.primary,
    borderRadius: 8,
    padding: 10,
    alignItems: 'center',
  },
  joinPublicText: { color: '#fff', fontWeight: '700' },
  modalOverlay: { flex: 1, backgroundColor: 'rgba(0,0,0,0.4)', justifyContent: 'flex-end' },
  modal: { backgroundColor: '#fff', borderTopLeftRadius: 16, borderTopRightRadius: 16, padding: 24 },
  modalTitle: { fontSize: 18, fontWeight: '700', marginBottom: 12 },
  modalHint: { color: colors.textMuted, marginBottom: 12 },
  typeHint: { color: colors.textMuted, fontSize: 13, marginBottom: 16, lineHeight: 18 },
  input: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 10,
    padding: 14,
    marginBottom: 12,
    fontSize: 16,
  },
  typeRow: { flexDirection: 'row', gap: 8, marginBottom: 8 },
  typeBtn: {
    flex: 1,
    padding: 12,
    borderRadius: 8,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: 'center',
  },
  typeBtnActive: { backgroundColor: colors.primary, borderColor: colors.primary },
  typeBtnTextActive: { color: '#fff', fontWeight: '700' },
  modalActions: { flexDirection: 'row', justifyContent: 'flex-end', gap: 20 },
  cancel: { color: colors.textMuted, fontSize: 16 },
  confirm: { color: colors.primary, fontWeight: '700', fontSize: 16 },
});
