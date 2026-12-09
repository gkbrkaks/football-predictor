import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../../i18n';
import { spacing, useTheme } from '../../theme';
import { PremiumBadge } from '../PremiumBadge';
import type { ProfileMe } from '../../types';

function greetingKey(hour: number) {
  if (hour >= 5 && hour < 12) return 'home.greetingMorning';
  if (hour >= 12 && hour < 18) return 'home.greetingDay';
  return 'home.greetingEvening';
}

/** Personal header: greeting, badge, bell and points · rank · level / XP. */
export function HomeHeader({ profile, unread, onBell, onProfile }: {
  profile: ProfileMe | null;
  unread: number;
  onBell: () => void;
  onProfile: () => void;
}) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const name = profile?.displayName ?? profile?.username ?? '';
  const xp = profile?.xp ?? 0;
  const level = Math.max(1, profile?.level ?? 1);
  const progress = (xp % 100) / 100;

  return (
    <View style={styles.hero}>
      <View pointerEvents="none" style={styles.glow} />
      <View pointerEvents="none" style={styles.ring} />

      <View style={styles.topRow}>
        <TouchableOpacity style={styles.who} onPress={onProfile} activeOpacity={0.8}>
          <View style={styles.avatar}>
            <Text style={styles.avatarText}>{name.charAt(0).toUpperCase() || '?'}</Text>
          </View>
          <View style={{ flexShrink: 1 }}>
            <Text style={styles.greeting}>{t(greetingKey(new Date().getHours()))},</Text>
            <View style={styles.nameRow}>
              <Text style={styles.name} numberOfLines={1}>{name}</Text>
              {profile?.premium && <PremiumBadge size={14} />}
            </View>
          </View>
        </TouchableOpacity>
        <TouchableOpacity style={styles.bell} onPress={onBell} accessibilityLabel="notifications">
          <Ionicons name="notifications" size={20} color={colors.onHero} />
          {unread > 0 && (
            <View style={styles.badge}>
              <Text style={styles.badgeText}>{unread > 9 ? '9+' : unread}</Text>
            </View>
          )}
        </TouchableOpacity>
      </View>

      <View style={styles.stats}>
        <View style={styles.stat}>
          <Text style={styles.statValue}>{(profile?.totalPoints ?? 0).toLocaleString()}</Text>
          <Text style={styles.statLabel}>{t('home.points')}</Text>
        </View>
        <View style={styles.divider} />
        <View style={styles.stat}>
          <Text style={styles.statValue}>{profile?.globalRank != null ? `#${profile.globalRank}` : '—'}</Text>
          <Text style={styles.statLabel}>{t('home.globalRank')}</Text>
        </View>
        <View style={styles.divider} />
        <View style={[styles.stat, { flex: 1.3 }]}>
          <Text style={styles.statValue}>{t('home.levelShort', { level })}</Text>
          <View style={styles.bar}>
            <View style={[styles.barFill, { width: `${Math.max(4, progress * 100)}%` }]} />
          </View>
          <Text style={styles.statLabel}>{t('home.xpProgress', { xp: xp % 100 })}</Text>
        </View>
      </View>
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    hero: {
      backgroundColor: colors.hero, borderRadius: 24, padding: spacing.lg, overflow: 'hidden', marginBottom: spacing.xl,
    },
    glow: {
      position: 'absolute', width: 260, height: 260, borderRadius: 130, backgroundColor: colors.heroSoft,
      opacity: 0.45, top: -130, right: -90,
    },
    ring: {
      position: 'absolute', width: 180, height: 180, borderRadius: 90, borderWidth: 1.5,
      borderColor: 'rgba(255,255,255,0.07)', bottom: -110, left: -40,
    },
    topRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: spacing.md },
    who: { flexDirection: 'row', alignItems: 'center', gap: spacing.md, flexShrink: 1 },
    avatar: {
      width: 48, height: 48, borderRadius: 24, backgroundColor: colors.selection, alignItems: 'center',
      justifyContent: 'center', borderWidth: 3, borderColor: 'rgba(255,255,255,0.2)',
    },
    avatarText: { fontSize: 20, fontWeight: '800', color: colors.hero },
    greeting: { color: colors.onHeroMuted, fontSize: 13, fontWeight: '600' },
    nameRow: { flexDirection: 'row', alignItems: 'center', gap: 6 },
    name: { color: colors.onHero, fontSize: 22, fontWeight: '800', letterSpacing: -0.4, flexShrink: 1 },
    bell: {
      width: 42, height: 42, borderRadius: 21, backgroundColor: 'rgba(255,255,255,0.12)',
      alignItems: 'center', justifyContent: 'center',
    },
    badge: {
      position: 'absolute', top: 4, right: 4, minWidth: 18, height: 18, borderRadius: 9, paddingHorizontal: 4,
      backgroundColor: colors.danger, alignItems: 'center', justifyContent: 'center', borderWidth: 2, borderColor: colors.hero,
    },
    badgeText: { color: '#fff', fontSize: 10, fontWeight: '800' },
    stats: {
      flexDirection: 'row', alignItems: 'center', marginTop: spacing.lg, paddingVertical: spacing.md,
      paddingHorizontal: spacing.sm, borderRadius: 16, backgroundColor: 'rgba(255,255,255,0.08)',
    },
    stat: { flex: 1, alignItems: 'center', gap: 2, paddingHorizontal: 4 },
    statValue: { color: colors.onHero, fontSize: 18, fontWeight: '800' },
    statLabel: { color: colors.onHeroMuted, fontSize: 11.5, fontWeight: '600' },
    divider: { width: 1, height: 34, backgroundColor: 'rgba(255,255,255,0.14)' },
    bar: { width: '80%', height: 5, borderRadius: 3, backgroundColor: 'rgba(255,255,255,0.15)', marginVertical: 3, overflow: 'hidden' },
    barFill: { height: '100%', borderRadius: 3, backgroundColor: colors.selection },
  });
}
