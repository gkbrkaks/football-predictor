import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { usePremium } from '../premium/PremiumContext';

/** Friend profile entry to the friend's coupons: open for premium, a teaser otherwise. */
export function FriendCouponsCard({ username, shared, onOpen, onPremium }: {
  username: string;
  /** false when the friend hides their coupons */
  shared: boolean;
  onOpen: () => void;
  onPremium: () => void;
}) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const premium = !!usePremium().status?.premium;
  const locked = !premium;

  if (!shared) {
    return (
      <View style={styles.card}>
        <View style={styles.head}>
          <Ionicons name="eye-off-outline" size={20} color={colors.textSecondary} />
          <Text style={styles.title}>{t('friendCoupons.title')}</Text>
        </View>
        <Text style={styles.text}>{t('friendCoupons.hidden', { username })}</Text>
      </View>
    );
  }

  return (
    <TouchableOpacity
      style={[styles.card, locked && styles.locked]}
      onPress={locked ? onPremium : onOpen}
      activeOpacity={0.85}
    >
      <View style={styles.head}>
        <Ionicons name="receipt-outline" size={20} color={colors.gold} />
        <Text style={styles.title}>{t('friendCoupons.title')}</Text>
        <Ionicons name={locked ? 'lock-closed' : 'chevron-forward'} size={16} color={colors.textLight} />
      </View>
      <Text style={styles.text}>
        {locked ? t('friendCoupons.lockedText', { username }) : t('friendCoupons.openText', { username })}
      </Text>
      {locked && <Text style={styles.cta}>{t('h2h.unlock')}</Text>}
    </TouchableOpacity>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      width: '100%', backgroundColor: colors.card, borderRadius: radius.lg, padding: spacing.lg,
      borderWidth: 1, borderColor: colors.borderLight, marginTop: spacing.md,
    },
    locked: { borderColor: colors.gold, borderStyle: 'dashed' },
    head: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginBottom: spacing.xs },
    title: { flex: 1, fontSize: 17, fontWeight: '700', color: colors.text },
    text: { color: colors.textSecondary, fontSize: 13, lineHeight: 18 },
    cta: { color: colors.gold, fontWeight: '700', marginTop: spacing.md },
  });
}
