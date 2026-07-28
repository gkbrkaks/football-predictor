import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import type { LeagueCardSummary } from '../types';

interface Props {
  card: LeagueCardSummary;
  title: string;
  accent: string;
  icon: keyof typeof Ionicons.glyphMap;
  onPress: () => void;
  onCreate?: () => void;
  onJoin?: () => void;
  onCoupon?: () => void;
}

export function LeagueArenaCard({ card, title, accent, icon, onPress, onCreate, onJoin, onCoupon }: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);

  return (
    <TouchableOpacity style={[styles.card, { borderLeftColor: accent }]} onPress={onPress} activeOpacity={0.88}>
      <View style={styles.header}>
        <View style={[styles.iconWrap, { backgroundColor: accent + '18' }]}>
          <Ionicons name={icon} size={20} color={accent} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.title}>{title}</Text>
          {card.joined && card.leagueName ? <Text style={styles.subtitle}>{card.leagueName}</Text> : null}
        </View>
        {card.joined && card.rank != null && (
          <View style={[styles.rankBadge, { backgroundColor: accent }]}>
            <Text style={styles.rankText}>#{card.rank}</Text>
          </View>
        )}
      </View>

      {card.joined ? (
        <>
          <View style={styles.statsRow}>
            <View style={styles.stat}>
              <Text style={[styles.statValue, { color: accent }]}>{card.creditBalance ?? 0}</Text>
              <Text style={styles.statLabel}>{t('common.credits')}</Text>
            </View>
            <View style={styles.statDivider} />
            <View style={styles.stat}>
              <Text style={[styles.statValue, { color: accent }]}>{card.memberCount ?? 0}</Text>
              <Text style={styles.statLabel}>{t('common.members')}</Text>
            </View>
          </View>
          <Text style={styles.lastCoupon}>
            {card.lastCoupon
              ? `${card.lastCoupon.stakeAmount} ${t('common.credits')} · ${card.lastCoupon.totalPoints} ${t('common.points')}`
              : t('home.noCoupon')}
          </Text>
          {onCoupon && (
            <TouchableOpacity style={[styles.couponBtn, { backgroundColor: accent }]} onPress={onCoupon}>
              <Ionicons name="add-circle-outline" size={18} color="#fff" />
              <Text style={styles.couponBtnText}>{t('leagueDetail.makeCoupon')}</Text>
            </TouchableOpacity>
          )}
        </>
      ) : (
        <View style={styles.emptyBox}>
          <Text style={styles.emptyText}>{t('home.notJoined')}</Text>
          <View style={styles.actionRow}>
            {card.canCreate && onCreate && (
              <TouchableOpacity style={[styles.outlineBtn, { borderColor: accent }]} onPress={onCreate}>
                <Text style={[styles.outlineText, { color: accent }]}>{t('common.create')}</Text>
              </TouchableOpacity>
            )}
            {card.canJoin && onJoin && (
              <TouchableOpacity style={[styles.solidBtn, { backgroundColor: accent }]} onPress={onJoin}>
                <Text style={styles.solidText}>{t('common.join')}</Text>
              </TouchableOpacity>
            )}
          </View>
        </View>
      )}

      <View style={styles.footer}>
        <Text style={[styles.goLink, { color: accent }]}>{t('home.viewDetails')}</Text>
        <Ionicons name="chevron-forward" size={16} color={accent} />
      </View>
    </TouchableOpacity>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      padding: spacing.lg,
      marginBottom: spacing.md,
      borderWidth: 1,
      borderColor: colors.borderLight,
      borderLeftWidth: 4,
    },
    header: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    iconWrap: { width: 40, height: 40, borderRadius: radius.md, alignItems: 'center', justifyContent: 'center' },
    title: { fontSize: 17, fontWeight: '700', color: colors.text },
    subtitle: { fontSize: 13, color: colors.textSecondary, marginTop: 2 },
    rankBadge: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: radius.full },
    rankText: { color: '#fff', fontWeight: '700', fontSize: 13 },
    statsRow: { flexDirection: 'row', marginTop: spacing.lg, backgroundColor: colors.background, borderRadius: radius.md, padding: spacing.md },
    stat: { flex: 1, alignItems: 'center' },
    statDivider: { width: 1, backgroundColor: colors.border },
    statValue: { fontSize: 22, fontWeight: '800' },
    statLabel: { fontSize: 11, color: colors.textLight, marginTop: 2, fontWeight: '600' },
    lastCoupon: { marginTop: spacing.md, fontSize: 12, color: colors.textSecondary },
    couponBtn: {
      marginTop: spacing.md,
      paddingVertical: 12,
      borderRadius: radius.md,
      alignItems: 'center',
      flexDirection: 'row',
      justifyContent: 'center',
      gap: 6,
    },
    couponBtnText: { color: '#fff', fontWeight: '700', fontSize: 15 },
    emptyBox: { marginTop: spacing.md },
    emptyText: { color: colors.textSecondary, marginBottom: spacing.md, fontSize: 14 },
    actionRow: { flexDirection: 'row', gap: spacing.sm },
    outlineBtn: { flex: 1, borderWidth: 1.5, borderRadius: radius.md, paddingVertical: 11, alignItems: 'center' },
    outlineText: { fontWeight: '700' },
    solidBtn: { flex: 1, borderRadius: radius.md, paddingVertical: 11, alignItems: 'center' },
    solidText: { color: '#fff', fontWeight: '700' },
    footer: { flexDirection: 'row', alignItems: 'center', justifyContent: 'flex-end', marginTop: spacing.md, gap: 2 },
    goLink: { fontWeight: '600', fontSize: 13 },
  });
}
