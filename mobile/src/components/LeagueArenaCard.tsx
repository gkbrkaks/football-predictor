import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { colors } from '../theme/colors';
import type { LeagueCardSummary } from '../types';

interface Props {
  card: LeagueCardSummary;
  title: string;
  accent: string;
  onPress: () => void;
  onCreate?: () => void;
  onJoin?: () => void;
  onCoupon?: () => void;
}

export function LeagueArenaCard({
  card,
  title,
  accent,
  onPress,
  onCreate,
  onJoin,
  onCoupon,
}: Props) {
  return (
    <TouchableOpacity style={[styles.card, { borderLeftColor: accent }]} onPress={onPress} activeOpacity={0.85}>
      <View style={styles.header}>
        <Text style={styles.title}>{title}</Text>
        {card.joined && card.rank != null && (
          <View style={[styles.rankBadge, { backgroundColor: accent }]}>
            <Text style={styles.rankText}>#{card.rank}</Text>
          </View>
        )}
      </View>

      {card.joined ? (
        <>
          <Text style={styles.leagueName}>{card.leagueName}</Text>
          <View style={styles.statsRow}>
            <View style={styles.stat}>
              <Text style={styles.statValue}>{card.creditBalance ?? 0}</Text>
              <Text style={styles.statLabel}>Kredi</Text>
            </View>
            <View style={styles.stat}>
              <Text style={styles.statValue}>{card.memberCount ?? 0}</Text>
              <Text style={styles.statLabel}>Üye</Text>
            </View>
          </View>
          {card.lastCoupon ? (
            <Text style={styles.lastCoupon}>
              Son kupon: {card.lastCoupon.stakeAmount} kr · {card.lastCoupon.totalPoints} puan
            </Text>
          ) : (
            <Text style={styles.lastCoupon}>Henüz kupon yok</Text>
          )}
          {onCoupon && (
            <TouchableOpacity style={[styles.couponBtn, { backgroundColor: accent }]} onPress={onCoupon}>
              <Text style={styles.couponBtnText}>Kupon Yap</Text>
            </TouchableOpacity>
          )}
        </>
      ) : (
        <View style={styles.emptyBox}>
          <Text style={styles.emptyText}>Henüz katılmadın</Text>
          <View style={styles.actionRow}>
            {card.canCreate && onCreate && (
              <TouchableOpacity style={styles.outlineBtn} onPress={onCreate}>
                <Text style={[styles.outlineText, { color: accent }]}>Oluştur</Text>
              </TouchableOpacity>
            )}
            {card.canJoin && onJoin && (
              <TouchableOpacity style={[styles.solidBtn, { backgroundColor: accent }]} onPress={onJoin}>
                <Text style={styles.solidText}>Katıl</Text>
              </TouchableOpacity>
            )}
          </View>
        </View>
      )}

      <Text style={styles.goLink}>Detay →</Text>
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.card,
    borderRadius: 14,
    padding: 16,
    marginBottom: 14,
    borderWidth: 1,
    borderColor: colors.border,
    borderLeftWidth: 5,
  },
  header: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' },
  title: { fontSize: 18, fontWeight: '700', color: colors.text },
  rankBadge: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: 12 },
  rankText: { color: '#fff', fontWeight: '700', fontSize: 13 },
  leagueName: { color: colors.textMuted, marginTop: 4, fontSize: 14 },
  statsRow: { flexDirection: 'row', gap: 24, marginTop: 14 },
  stat: { alignItems: 'flex-start' },
  statValue: { fontSize: 22, fontWeight: '700', color: colors.primary },
  statLabel: { fontSize: 12, color: colors.textMuted, marginTop: 2 },
  lastCoupon: { marginTop: 10, fontSize: 12, color: colors.textMuted },
  couponBtn: {
    marginTop: 12,
    paddingVertical: 10,
    borderRadius: 8,
    alignItems: 'center',
  },
  couponBtnText: { color: '#fff', fontWeight: '700' },
  emptyBox: { marginTop: 12 },
  emptyText: { color: colors.textMuted, marginBottom: 10 },
  actionRow: { flexDirection: 'row', gap: 8 },
  outlineBtn: {
    flex: 1,
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    paddingVertical: 10,
    alignItems: 'center',
  },
  outlineText: { fontWeight: '700' },
  solidBtn: {
    flex: 1,
    borderRadius: 8,
    paddingVertical: 10,
    alignItems: 'center',
  },
  solidText: { color: '#fff', fontWeight: '700' },
  goLink: { marginTop: 12, color: colors.primary, fontWeight: '600', fontSize: 13, textAlign: 'right' },
});
