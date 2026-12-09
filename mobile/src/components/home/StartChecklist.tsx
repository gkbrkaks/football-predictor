import { useCallback, useEffect, useMemo, useState } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { radius, spacing, useTheme } from '../../theme';
import { useTranslation } from '../../i18n';
import type { HomeSummary, LeagueCardSummary, ProfileMe } from '../../types';
import { getChecklistState, setChecklistState } from '../../utils/onboarding';
import {
  getPermission,
  openSystemSettings,
  registerDevice,
  requestPermission,
  type PushPermission,
} from '../../push/push';

type ItemKey = 'coupon' | 'league' | 'friend' | 'push';

interface Props {
  summary: HomeSummary;
  profile: ProfileMe | null;
  onCoupon: () => void;
  onLeague: () => void;
  onFriend: () => void;
}

const ICONS: Record<ItemKey, keyof typeof Ionicons.glyphMap> = {
  coupon: 'receipt-outline',
  league: 'trophy-outline',
  friend: 'person-add-outline',
  push: 'notifications-outline',
};

/** "Getting started" card for new accounts: first coupon, a league, a friend, notifications. */
export function StartChecklist({ summary, profile, onCoupon, onLeague, onFriend }: Props) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const userId = profile?.id ?? null;
  const [active, setActive] = useState(false);
  const [permission, setPermission] = useState<PushPermission>('unavailable');

  useEffect(() => {
    if (userId == null) return;
    getChecklistState(userId).then((s) => setActive(s === 'active'));
  }, [userId]);

  // re-read on focus: the user may have turned notifications on in the system settings
  useFocusEffect(
    useCallback(() => {
      getPermission().then(setPermission).catch(() => undefined);
    }, [])
  );

  if (!active || userId == null) return null;

  const leagues: (LeagueCardSummary | undefined)[] = [
    summary.global,
    ...(summary.privateLeagues ?? [summary.privateLeague]),
    ...(summary.publicLeagues ?? [summary.publicLeague]),
  ];
  const done: Record<ItemKey, boolean> = {
    coupon: leagues.some((l) => !!l?.lastCoupon),
    league: summary.privateLeague.joined || summary.publicLeague.joined
      || !!summary.privateLeagues?.length || !!summary.publicLeagues?.length,
    friend: (profile?.friendCount ?? 0) > 0 || (profile?.outgoingFriendRequestCount ?? 0) > 0,
    push: permission === 'granted',
  };
  // no Firebase in this build (web preview / dev): the notification step cannot be done here
  const keys: ItemKey[] = permission === 'unavailable' ? ['coupon', 'league', 'friend'] : ['coupon', 'league', 'friend', 'push'];
  const completed = keys.filter((k) => done[k]).length;
  const allDone = completed === keys.length;

  const dismiss = () => {
    setChecklistState(userId, 'dismissed');
    setActive(false);
  };

  const enablePush = async () => {
    const result = await requestPermission();
    if (result === 'granted') {
      await registerDevice().catch(() => undefined);
    } else if (result === 'denied') {
      openSystemSettings();
    }
    setPermission(await getPermission());
  };

  const actions: Record<ItemKey, () => void> = {
    coupon: onCoupon,
    league: onLeague,
    friend: onFriend,
    push: () => void enablePush(),
  };

  return (
    <View style={styles.card}>
      <View style={styles.head}>
        <View style={styles.headText}>
          <Text style={styles.title}>{allDone ? t('onboarding.allDone') : t('onboarding.title')}</Text>
          {!allDone && <Text style={styles.subtitle}>{t('onboarding.subtitle', { done: completed, total: keys.length })}</Text>}
        </View>
        <TouchableOpacity onPress={dismiss} hitSlop={10} accessibilityRole="button" accessibilityLabel={t('onboarding.dismiss')}>
          {allDone ? (
            <Text style={styles.hide}>{t('onboarding.dismiss')}</Text>
          ) : (
            <Ionicons name="close" size={20} color={colors.onHeroMuted} />
          )}
        </TouchableOpacity>
      </View>

      <View style={styles.progress}>
        <View style={[styles.progressFill, { width: `${(completed / keys.length) * 100}%` }]} />
      </View>

      {!allDone &&
        keys.map((k) => (
          <TouchableOpacity
            key={k}
            style={styles.item}
            onPress={done[k] ? undefined : actions[k]}
            disabled={done[k]}
            activeOpacity={0.8}
            accessibilityRole="button"
          >
            <View style={[styles.check, done[k] && styles.checkDone]}>
              <Ionicons name={done[k] ? 'checkmark' : ICONS[k]} size={16} color={done[k] ? colors.onSelection : colors.onHero} />
            </View>
            <View style={styles.itemBody}>
              <Text style={[styles.itemTitle, done[k] && styles.itemTitleDone]}>{t(`onboarding.${k}`)}</Text>
              {!done[k] && <Text style={styles.itemHint}>{t(`onboarding.${k}Hint`)}</Text>}
            </View>
            {!done[k] && <Ionicons name="chevron-forward" size={18} color={colors.onHeroMuted} />}
          </TouchableOpacity>
        ))}
    </View>
  );
}

function createStyles(c: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: { backgroundColor: c.hero, borderRadius: radius.xl, padding: spacing.lg, gap: spacing.sm, marginBottom: spacing.lg },
    head: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm },
    headText: { flex: 1 },
    title: { color: c.onHero, fontSize: 18, fontWeight: '800' },
    subtitle: { color: c.onHeroMuted, fontSize: 13, marginTop: 2 },
    hide: { color: c.selection, fontWeight: '800', fontSize: 14 },
    progress: { height: 6, borderRadius: 3, backgroundColor: 'rgba(255,255,255,0.15)', overflow: 'hidden', marginBottom: spacing.xs },
    progressFill: { height: '100%', borderRadius: 3, backgroundColor: c.selection },
    item: {
      flexDirection: 'row', alignItems: 'center', gap: spacing.md, paddingVertical: spacing.sm,
      paddingHorizontal: spacing.sm, borderRadius: radius.md, backgroundColor: 'rgba(255,255,255,0.06)',
    },
    check: {
      width: 30, height: 30, borderRadius: 15, alignItems: 'center', justifyContent: 'center',
      borderWidth: 1.5, borderColor: 'rgba(255,255,255,0.35)',
    },
    checkDone: { backgroundColor: c.selection, borderColor: c.selection },
    itemBody: { flex: 1 },
    itemTitle: { color: c.onHero, fontSize: 15, fontWeight: '700' },
    itemTitleDone: { color: c.onHeroMuted, textDecorationLine: 'line-through' },
    itemHint: { color: c.onHeroMuted, fontSize: 12, marginTop: 1 },
  });
}
