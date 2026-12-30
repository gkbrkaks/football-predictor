import { useEffect, useMemo, useState } from 'react';
import { ActivityIndicator, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { usePremium } from '../premium/PremiumContext';
import { friendService } from '../services/friendService';
import type { HeadToHead, SettlementResult } from '../types';
import { extractError } from '../utils/errors';
import { PremiumBadge } from './PremiumBadge';

/** Premium: head-to-head stats with a friend. Free users see a locked teaser that opens the paywall. */
export function HeadToHeadCard({ friendId, onOpenPremium }: { friendId: number; onOpenPremium: () => void }) {
  const { colors } = useTheme();
  const { t, dateLocale } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const { status } = usePremium();
  const premium = !!status?.premium;
  const [data, setData] = useState<HeadToHead | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!premium) return;
    friendService
      .headToHead(friendId)
      .then(({ data: d }) => setData(d))
      .catch((e) => setError(extractError(e)));
  }, [friendId, premium]);

  if (!premium) {
    return (
      <TouchableOpacity style={[styles.card, styles.locked]} onPress={onOpenPremium} activeOpacity={0.85}>
        <View style={styles.headRow}>
          <Ionicons name="git-compare" size={20} color={colors.gold} />
          <Text style={styles.title}>{t('h2h.title')}</Text>
          <Ionicons name="lock-closed" size={16} color={colors.textLight} />
        </View>
        <Text style={styles.muted}>{t('h2h.lockedText')}</Text>
        <Text style={styles.cta}>{t('h2h.unlock')}</Text>
      </TouchableOpacity>
    );
  }

  if (error) {
    return (
      <View style={styles.card}>
        <Text style={styles.title}>{t('h2h.title')}</Text>
        <Text style={styles.muted}>{error}</Text>
      </View>
    );
  }
  if (!data) {
    return (
      <View style={[styles.card, { alignItems: 'center' }]}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  const rows: { label: string; me: string; them: string; meBetter: boolean | null }[] = [
    cmp(t('h2h.hitRate'), data.me.hitRate, data.friend.hitRate, (v) => {
      try {
        return new Intl.NumberFormat(dateLocale, { style: 'percent', maximumFractionDigits: 1 }).format(v / 100);
      } catch {
        return `%${v}`;
      }
    }),
    {
      ...cmp(t('h2h.wonPicks'), data.me.wonPicks, data.friend.wonPicks, String),
      me: `${data.me.wonPicks}/${data.me.settledPicks}`,
      them: `${data.friend.wonPicks}/${data.friend.settledPicks}`,
    },
    cmp(t('h2h.wonCoupons'), data.me.wonCoupons, data.friend.wonCoupons, String),
    cmp(t('h2h.points'), data.me.totalPoints, data.friend.totalPoints, String),
    cmp(t('h2h.bestOdds'), data.me.bestWinningOdds ?? 0, data.friend.bestWinningOdds ?? 0, (v) => (v ? v.toFixed(2) : '-')),
  ];

  return (
    <View style={styles.card}>
      <View style={styles.headRow}>
        <Ionicons name="git-compare" size={20} color={colors.gold} />
        <Text style={styles.title}>{t('h2h.title')}</Text>
      </View>

      <View style={styles.names}>
        <Text style={[styles.name, { textAlign: 'left' }]} numberOfLines={1}>{t('h2h.you')}</Text>
        <View style={styles.nameRight}>
          <Text style={[styles.name, { textAlign: 'right' }]} numberOfLines={1}>{data.friend.username}</Text>
          {data.friend.premium && <PremiumBadge size={12} />}
        </View>
      </View>

      <View style={styles.score}>
        <Text style={[styles.big, data.meAhead > data.friendAhead && { color: colors.primary }]}>{data.meAhead}</Text>
        <View style={{ alignItems: 'center' }}>
          <Text style={styles.scoreLabel}>{t('h2h.commonMatches', { count: data.commonMatches })}</Text>
          <Text style={styles.muted}>{t('h2h.draws', { count: data.draws })}</Text>
        </View>
        <Text style={[styles.big, data.friendAhead > data.meAhead && { color: colors.primary }]}>{data.friendAhead}</Text>
      </View>

      {rows.map((r) => (
        <View key={r.label} style={styles.statRow}>
          <Text style={[styles.statVal, r.meBetter === true && styles.better]}>{r.me}</Text>
          <Text style={styles.statLabel}>{r.label}</Text>
          <Text style={[styles.statVal, { textAlign: 'right' }, r.meBetter === false && styles.better]}>{r.them}</Text>
        </View>
      ))}

      {data.recent.length > 0 ? (
        <>
          <Text style={styles.sub}>{t('h2h.recent')}</Text>
          {data.recent.map((m) => (
            <View key={m.matchId} style={styles.match}>
              <Text style={styles.matchTitle} numberOfLines={1}>
                {m.homeTeam} {m.homeScore ?? '-'}-{m.awayScore ?? '-'} {m.awayTeam}
              </Text>
              <Text style={styles.matchDate}>{new Date(m.kickoffAt).toLocaleDateString(dateLocale)}</Text>
              <View style={styles.picks}>
                <Pick label={m.myPick} result={m.myResult} styles={styles} colors={colors} />
                <Pick label={m.friendPick} result={m.friendResult} styles={styles} colors={colors} right />
              </View>
            </View>
          ))}
        </>
      ) : (
        <Text style={[styles.muted, { marginTop: spacing.md }]}>{t('h2h.noCommon')}</Text>
      )}
    </View>
  );
}

function cmp(label: string, me: number, them: number, fmt: (v: number) => string) {
  return { label, me: fmt(me), them: fmt(them), meBetter: me === them ? null : me > them };
}

function Pick({ label, result, right, styles, colors }: {
  label: string; result: SettlementResult; right?: boolean;
  styles: ReturnType<typeof createStyles>; colors: ReturnType<typeof useTheme>['colors'];
}) {
  const won = result === 'WON' || result === 'HALF_WON';
  return (
    <View style={[styles.pick, right && { justifyContent: 'flex-end' }]}>
      {!right && <Ionicons name={won ? 'checkmark-circle' : 'close-circle'} size={14} color={won ? colors.success : colors.danger} />}
      <Text style={styles.pickText} numberOfLines={1}>{label}</Text>
      {right && <Ionicons name={won ? 'checkmark-circle' : 'close-circle'} size={14} color={won ? colors.success : colors.danger} />}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      width: '100%', backgroundColor: colors.card, borderRadius: radius.lg, padding: spacing.lg,
      borderWidth: 1, borderColor: colors.borderLight, marginTop: spacing.xl,
    },
    locked: { borderColor: colors.gold, borderStyle: 'dashed' },
    headRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginBottom: spacing.sm },
    title: { flex: 1, fontSize: 17, fontWeight: '700', color: colors.text },
    muted: { color: colors.textSecondary, fontSize: 13, lineHeight: 18 },
    cta: { color: colors.gold, fontWeight: '700', marginTop: spacing.md },
    names: { flexDirection: 'row', justifyContent: 'space-between', marginTop: spacing.xs },
    nameRight: { flexDirection: 'row', alignItems: 'center', gap: 4, maxWidth: '60%' },
    name: { fontWeight: '700', color: colors.text, fontSize: 14 },
    score: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginVertical: spacing.md },
    big: { fontSize: 34, fontWeight: '800', color: colors.text, minWidth: 48, textAlign: 'center' },
    scoreLabel: { fontWeight: '600', color: colors.text, fontSize: 13 },
    statRow: {
      flexDirection: 'row', alignItems: 'center', paddingVertical: spacing.sm,
      borderTopWidth: 1, borderTopColor: colors.borderLight,
    },
    statVal: { width: 70, fontWeight: '700', color: colors.textSecondary },
    better: { color: colors.primary },
    statLabel: { flex: 1, textAlign: 'center', color: colors.textSecondary, fontSize: 13 },
    sub: { fontWeight: '700', color: colors.text, marginTop: spacing.lg, marginBottom: spacing.sm },
    match: { paddingVertical: spacing.sm, borderTopWidth: 1, borderTopColor: colors.borderLight },
    matchTitle: { fontWeight: '600', color: colors.text, fontSize: 13 },
    matchDate: { color: colors.textLight, fontSize: 11, marginTop: 2 },
    picks: { flexDirection: 'row', justifyContent: 'space-between', marginTop: 4, gap: spacing.sm },
    pick: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: 4 },
    pickText: { color: colors.textSecondary, fontSize: 12, flexShrink: 1 },
  });
}
