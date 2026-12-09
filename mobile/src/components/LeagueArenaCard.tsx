import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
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
  /** Dark featured card (used for the global league). */
  hero?: boolean;
  /** Read-only league (premium ended): keep this one active instead. */
  onActivate?: () => void;
  onPremium?: () => void;
}

export function LeagueArenaCard({
  card,
  title,
  accent,
  icon,
  onPress,
  onCreate,
  onJoin,
  onCoupon,
  hero = false,
  onActivate,
  onPremium,
}: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors, hero), [colors, hero]);
  const fg = hero ? colors.onHero : accent;

  return (
    <TouchableOpacity style={styles.card} onPress={onPress} activeOpacity={0.88}>
      <View style={styles.header}>
        <View style={[styles.iconWrap, { backgroundColor: hero ? 'rgba(255,255,255,0.14)' : accent + '18' }]}>
          <Ionicons name={icon} size={20} color={fg} />
        </View>
        <View style={{ flex: 1 }}>
          <Text style={styles.title}>{title}</Text>
          {card.joined && card.leagueName && card.leagueType !== 'GLOBAL' ? <Text style={styles.subtitle}>{card.leagueName}</Text> : null}
        </View>
        {card.readOnly && (
          <View style={styles.readOnlyBadge}>
            <Ionicons name="lock-closed" size={11} color={colors.textSecondary} />
            <Text style={styles.readOnlyBadgeText}>{t('premium.readOnly')}</Text>
          </View>
        )}
        {card.joined && card.rank != null && (
          <View style={[styles.rankBadge, { backgroundColor: hero ? colors.selection : accent }]}>
            <Text style={styles.rankText}>#{card.rank}</Text>
          </View>
        )}
      </View>

      {card.joined ? (
        <>
          <View style={styles.statsRow}>
            <View style={styles.stat}>
              <Text style={[styles.statValue, { color: fg }]}>{card.creditBalance ?? 0}</Text>
              <Text style={styles.statLabel}>{t('common.credits')}</Text>
            </View>
            <View style={styles.statDivider} />
            <View style={styles.stat}>
              <Text style={[styles.statValue, { color: fg }]}>{card.memberCount ?? 0}</Text>
              <Text style={styles.statLabel}>{t('common.members')}</Text>
            </View>
          </View>
          <Text style={styles.lastCoupon}>
            {card.lastCoupon
              ? `${card.lastCoupon.stakeAmount} ${t('common.credits')} · ${card.lastCoupon.totalPoints} ${t('common.points')}`
              : t('home.noCoupon')}
          </Text>
          {card.readOnly ? (
            <View style={styles.readOnlyBox}>
              <Text style={styles.readOnlyText}>{t('premium.readOnlyHint')}</Text>
              <View style={styles.actionRow}>
                {onActivate && (
                  <TouchableOpacity style={[styles.outlineBtn, { borderColor: accent }]} onPress={onActivate}>
                    <Text style={[styles.outlineText, { color: accent }]}>{t('premium.makeActive')}</Text>
                  </TouchableOpacity>
                )}
                {onPremium && (
                  <TouchableOpacity style={[styles.solidBtn, { backgroundColor: colors.selection }]} onPress={onPremium}>
                    <Text style={[styles.solidText, { color: colors.onSelection }]}>{t('premium.subscribe')}</Text>
                  </TouchableOpacity>
                )}
              </View>
            </View>
          ) : onCoupon && (
            <TouchableOpacity style={[styles.couponBtn, { backgroundColor: hero ? colors.selection : accent }]} onPress={onCoupon}>
              <Ionicons name="add-circle-outline" size={18} color={hero ? colors.onSelection : '#fff'} />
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
        <Text style={[styles.goLink, { color: fg }]}>{t('home.viewDetails')}</Text>
        <Ionicons name="chevron-forward" size={16} color={fg} />
      </View>
    </TouchableOpacity>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors'], hero: boolean) {
  const text = hero ? colors.onHero : colors.text;
  const sub = hero ? colors.onHeroMuted : colors.textSecondary;
  return StyleSheet.create({
    card: {
      flex: 1,
      backgroundColor: hero ? colors.hero : colors.card,
      borderRadius: radius.xl,
      padding: spacing.lg,
      borderWidth: hero ? 0 : 1,
      borderColor: colors.borderLight,
    },
    header: { flexDirection: 'row', alignItems: 'center', gap: spacing.md },
    iconWrap: { width: 40, height: 40, borderRadius: radius.md, alignItems: 'center', justifyContent: 'center' },
    title: { fontSize: 18, fontWeight: '800', color: text },
    subtitle: { fontSize: 13, color: sub, marginTop: 2 },
    rankBadge: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: radius.full },
    rankText: { color: hero ? colors.onSelection : '#fff', fontWeight: '800', fontSize: 13 },
    statsRow: {
      flexDirection: 'row',
      marginTop: spacing.lg,
      backgroundColor: hero ? 'rgba(255,255,255,0.08)' : colors.background,
      borderRadius: radius.md,
      padding: spacing.md,
    },
    stat: { flex: 1, alignItems: 'center' },
    statDivider: { width: 1, backgroundColor: hero ? 'rgba(255,255,255,0.16)' : colors.border },
    statValue: { fontSize: 24, fontWeight: '800' },
    statLabel: { fontSize: 11, color: hero ? colors.onHeroMuted : colors.textLight, marginTop: 2, fontWeight: '700', textTransform: 'uppercase' },
    lastCoupon: { marginTop: spacing.md, fontSize: 12, color: sub },
    couponBtn: {
      marginTop: spacing.md,
      paddingVertical: 12,
      borderRadius: radius.md,
      alignItems: 'center',
      flexDirection: 'row',
      justifyContent: 'center',
      gap: 6,
    },
    couponBtnText: { color: hero ? colors.onSelection : '#fff', fontWeight: '800', fontSize: 15 },
    emptyBox: { marginTop: spacing.md },
    emptyText: { color: sub, marginBottom: spacing.md, fontSize: 14 },
    actionRow: { flexDirection: 'row', gap: spacing.sm },
    outlineBtn: { flex: 1, borderWidth: 1.5, borderRadius: radius.md, paddingVertical: 11, alignItems: 'center' },
    outlineText: { fontWeight: '700' },
    solidBtn: { flex: 1, borderRadius: radius.md, paddingVertical: 11, alignItems: 'center' },
    solidText: { color: '#fff', fontWeight: '700' },
    readOnlyBadge: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: 4,
      backgroundColor: colors.background,
      borderRadius: radius.full,
      paddingHorizontal: 8,
      paddingVertical: 3,
    },
    readOnlyBadgeText: { fontSize: 11, fontWeight: '800', color: colors.textSecondary },
    readOnlyBox: { marginTop: spacing.md, gap: spacing.sm },
    readOnlyText: { fontSize: 13, color: sub, lineHeight: 18 },
    footer: { flexDirection: 'row', alignItems: 'center', justifyContent: 'flex-end', marginTop: 'auto', paddingTop: spacing.md, gap: 2 },
    goLink: { fontWeight: '600', fontSize: 13 },
  });
}
