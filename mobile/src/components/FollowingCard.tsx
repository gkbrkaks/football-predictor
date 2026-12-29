import { useCallback, useMemo, useState } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { Avatar } from './ui';
import { PremiumBadge } from './PremiumBadge';
import { friendService } from '../services/friendService';
import type { FollowedUser } from '../types';

export const MAX_FOLLOWS = 5;

/** Profile: players I follow (premium) with a shortcut to their profile. */
export function FollowingCard({ onOpenProfile }: { onOpenProfile: (userId: number) => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [items, setItems] = useState<FollowedUser[] | null>(null);

  const load = useCallback(() => {
    friendService.follows().then(({ data }) => setItems(data)).catch(() => setItems([]));
  }, []);
  useFocusEffect(load);

  if (items == null) return null;
  return (
    <View style={styles.card}>
      <View style={styles.head}>
        <Ionicons name="star" size={18} color={colors.gold} />
        <Text style={styles.title}>{t('follow.myTitle')}</Text>
        <Text style={styles.count}>{t('follow.myCount', { count: items.length, max: MAX_FOLLOWS })}</Text>
      </View>
      {items.length === 0 ? (
        <Text style={styles.empty}>{t('follow.myEmpty')}</Text>
      ) : (
        items.map((f) => (
          <TouchableOpacity key={f.userId} style={styles.row} onPress={() => onOpenProfile(f.userId)} activeOpacity={0.8}>
            <Avatar name={f.username} size={32} />
            <Text style={styles.name} numberOfLines={1}>{f.username}</Text>
            {f.premium && <PremiumBadge size={12} />}
            <Ionicons name="chevron-forward" size={16} color={colors.textLight} />
          </TouchableOpacity>
        ))
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      backgroundColor: colors.card, borderRadius: radius.lg, padding: spacing.lg,
      borderWidth: 1, borderColor: colors.borderLight, marginTop: spacing.lg,
    },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginBottom: spacing.sm },
    title: { flex: 1, fontSize: 17, fontWeight: '700', color: colors.text },
    count: { color: colors.textSecondary, fontWeight: '700' },
    empty: { color: colors.textSecondary, fontSize: 13, lineHeight: 18 },
    row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, paddingVertical: 8 },
    name: { flex: 1, color: colors.text, fontSize: 15, fontWeight: '600' },
  });
}
