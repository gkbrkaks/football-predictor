import { useMemo } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { radius, spacing, useTheme } from '../../theme';
import { useTranslation } from '../../i18n';

/** Small, static mock-ups of the real screens used on the first-run tour slides. */

type Colors = ReturnType<typeof useTheme>['colors'];

function useStyles() {
  const { colors } = useTheme();
  return { colors, styles: useMemo(() => createStyles(colors), [colors]) };
}

function Team({ code, name, styles }: { code: string; name: string; styles: ReturnType<typeof createStyles> }) {
  return (
    <View style={styles.team}>
      <View style={styles.teamDot}><Text style={styles.teamCode}>{code}</Text></View>
      <Text style={styles.teamName} numberOfLines={1}>{name}</Text>
    </View>
  );
}

/** Slide 1: a match row with the "1" odds picked. */
export function PickDemo() {
  const { styles } = useStyles();
  const { t } = useTranslation();
  const odds = [
    { label: '1', value: '2.10', picked: true },
    { label: 'X', value: '3.40', picked: false },
    { label: '2', value: '3.25', picked: false },
  ];
  return (
    <View style={styles.card}>
      <Text style={styles.cardLabel}>{t('tour.demoOdds')}</Text>
      <View style={styles.matchRow}>
        <View style={styles.teams}>
          <Team code="GS" name="Galatasaray" styles={styles} />
          <Team code="FB" name="Fenerbahçe" styles={styles} />
        </View>
        <View style={styles.oddsRow}>
          {odds.map((o) => (
            <View key={o.label} style={[styles.odd, o.picked && styles.oddPicked]}>
              <Text style={[styles.oddLabel, o.picked && styles.oddLabelPicked]}>{o.label}</Text>
              <Text style={[styles.oddValue, o.picked && styles.oddValuePicked]}>{o.value}</Text>
            </View>
          ))}
        </View>
      </View>
      <View style={styles.tapHint}>
        <Ionicons name="hand-left-outline" size={18} color={styles.tapHintText.color} />
      </View>
    </View>
  );
}

/** Slide 2: a coupon with two picks, stake and potential points. */
export function CouponDemo() {
  const { styles } = useStyles();
  const { t } = useTranslation();
  const picks = [
    { match: 'Galatasaray – Fenerbahçe', pick: '1', odds: '2.10' },
    { match: 'Arsenal – Liverpool', pick: 'X', odds: '3.55' },
  ];
  return (
    <View style={styles.card}>
      {picks.map((p) => (
        <View key={p.match} style={styles.pickRow}>
          <Text style={styles.pickMatch} numberOfLines={1}>{p.match}</Text>
          <View style={styles.pickChip}><Text style={styles.pickChipText}>{p.pick}</Text></View>
          <Text style={styles.pickOdds}>{p.odds}</Text>
        </View>
      ))}
      <View style={styles.divider} />
      <View style={styles.sumRow}>
        <View>
          <Text style={styles.sumLabel}>{t('tour.demoStake')}</Text>
          <Text style={styles.sumValue}>100</Text>
        </View>
        <Text style={styles.op}>×</Text>
        <View>
          <Text style={styles.sumLabel}>{t('tour.demoTotal')}</Text>
          <Text style={styles.sumValue}>7.46</Text>
        </View>
        <Text style={styles.op}>=</Text>
        <View>
          <Text style={styles.sumLabel}>{t('tour.demoPoints')}</Text>
          <Text style={[styles.sumValue, styles.gold]}>746</Text>
        </View>
      </View>
    </View>
  );
}

/** Slide 3: a settled, winning coupon. */
export function WinDemo() {
  const { styles, colors } = useStyles();
  const { t } = useTranslation();
  const rows = [
    { match: 'Galatasaray 2-1 Fenerbahçe', odds: '2.10' },
    { match: 'Arsenal 1-1 Liverpool', odds: '3.55' },
  ];
  return (
    <View style={styles.card}>
      <View style={styles.wonHead}>
        <View style={styles.wonBadge}><Text style={styles.wonBadgeText}>{t('tour.demoWon')}</Text></View>
        <Text style={[styles.sumValue, styles.gold]}>+746</Text>
      </View>
      {rows.map((r) => (
        <View key={r.match} style={styles.pickRow}>
          <Text style={styles.pickMatch} numberOfLines={1}>{r.match}</Text>
          <Text style={styles.pickOdds}>{r.odds}</Text>
          <Ionicons name="checkmark-circle" size={20} color={colors.success} />
        </View>
      ))}
    </View>
  );
}

/** Slide 4: a private league ranking with the weekly credit chip. */
export function LeagueDemo() {
  const { styles } = useStyles();
  const { t } = useTranslation();
  const rows = [
    { rank: 1, name: 'deniz', points: 1287 },
    { rank: 2, name: t('tour.demoYou'), points: 1104, me: true },
    { rank: 3, name: 'ayşe', points: 862 },
  ];
  return (
    <View style={styles.card}>
      <View style={styles.weekly}>
        <Ionicons name="wallet-outline" size={16} color={styles.weeklyText.color} />
        <Text style={styles.weeklyText}>{t('tour.demoWeekly')}</Text>
      </View>
      {rows.map((r) => (
        <View key={r.rank} style={[styles.rankRow, r.me && styles.rankRowMe]}>
          <View style={[styles.rankNo, r.rank === 1 && styles.rankNoFirst]}>
            <Text style={styles.rankNoText}>{r.rank}</Text>
          </View>
          <Text style={[styles.rankName, r.me && styles.rankNameMe]}>{r.name}</Text>
          <Text style={styles.rankPoints}>{r.points}</Text>
        </View>
      ))}
    </View>
  );
}

function createStyles(c: Colors) {
  return StyleSheet.create({
    card: {
      width: '100%', backgroundColor: c.card, borderRadius: radius.xl, padding: spacing.lg,
      borderWidth: 1, borderColor: c.borderLight, gap: spacing.sm,
    },
    cardLabel: { fontSize: 12, fontWeight: '700', color: c.textMuted, textTransform: 'uppercase', letterSpacing: 0.6 },
    matchRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    teams: { flex: 1, gap: spacing.sm },
    team: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    teamDot: { width: 26, height: 26, borderRadius: 13, backgroundColor: c.primary, alignItems: 'center', justifyContent: 'center' },
    teamCode: { color: c.onHero, fontSize: 10, fontWeight: '800' },
    teamName: { flex: 1, fontSize: 15, fontWeight: '700', color: c.text },
    oddsRow: { flexDirection: 'row', gap: 6 },
    odd: {
      width: 50, paddingVertical: 8, borderRadius: radius.md, borderWidth: 1, borderColor: c.border,
      alignItems: 'center', backgroundColor: c.surface,
    },
    oddPicked: { backgroundColor: c.selection, borderColor: c.selection },
    oddLabel: { fontSize: 11, fontWeight: '700', color: c.textMuted },
    oddLabelPicked: { color: c.onSelection },
    oddValue: { fontSize: 15, fontWeight: '800', color: c.text },
    oddValuePicked: { color: c.onSelection },
    tapHint: { position: 'absolute', right: 74, bottom: 6 },
    tapHintText: { color: c.textMuted },
    pickRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm },
    pickMatch: { flex: 1, fontSize: 14, fontWeight: '600', color: c.text },
    pickChip: { backgroundColor: c.selection, borderRadius: 6, paddingHorizontal: 7, paddingVertical: 2 },
    pickChipText: { fontSize: 12, fontWeight: '800', color: c.onSelection },
    pickOdds: { fontSize: 15, fontWeight: '800', color: c.text, minWidth: 40, textAlign: 'right' },
    divider: { height: 1, backgroundColor: c.borderLight, marginVertical: spacing.xs },
    sumRow: { flexDirection: 'row', alignItems: 'flex-end', justifyContent: 'space-between' },
    sumLabel: { fontSize: 11, color: c.textMuted, fontWeight: '600' },
    sumValue: { fontSize: 20, fontWeight: '800', color: c.text },
    gold: { color: c.accent },
    op: { fontSize: 18, color: c.textMuted, paddingBottom: 2 },
    wonHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginBottom: spacing.xs },
    wonBadge: { backgroundColor: c.success, borderRadius: radius.full, paddingHorizontal: 10, paddingVertical: 3 },
    wonBadgeText: { color: c.onHero, fontSize: 12, fontWeight: '800' },
    weekly: {
      flexDirection: 'row', alignItems: 'center', gap: 6, alignSelf: 'flex-start',
      backgroundColor: c.selection, borderRadius: 99, paddingHorizontal: 10, paddingVertical: 4, marginBottom: spacing.xs,
    },
    weeklyText: { color: c.onSelection, fontSize: 12, fontWeight: '800' },
    rankRow: {
      flexDirection: 'row', alignItems: 'center', gap: spacing.sm, padding: spacing.sm,
      borderRadius: radius.md, borderWidth: 1, borderColor: c.borderLight,
    },
    rankRowMe: { borderColor: c.primary },
    rankNo: { width: 26, height: 26, borderRadius: 13, backgroundColor: c.background, alignItems: 'center', justifyContent: 'center' },
    rankNoFirst: { backgroundColor: c.selection },
    rankNoText: { fontSize: 13, fontWeight: '800', color: c.text },
    rankName: { flex: 1, fontSize: 15, fontWeight: '700', color: c.text },
    rankNameMe: { color: c.primary },
    rankPoints: { fontSize: 15, fontWeight: '800', color: c.text },
  });
}
