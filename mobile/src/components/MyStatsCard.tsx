import { useMemo } from 'react';
import { StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { usePremium } from '../premium/PremiumContext';

/** Profile entry to "İstatistiklerim": opens the stats for premium, a teaser otherwise. */
export function MyStatsCard({ onOpen, onPremium }: { onOpen: () => void; onPremium: () => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const locked = !usePremium().status?.premium;

  return (
    <TouchableOpacity
      style={[styles.card, locked && styles.locked]}
      onPress={locked ? onPremium : onOpen}
      activeOpacity={0.85}
      accessibilityRole="button"
    >
      <View style={styles.icon}>
        <Ionicons name="stats-chart" size={20} color={colors.gold} />
      </View>
      <View style={{ flex: 1 }}>
        <Text style={styles.title}>{t('myStats.title')}</Text>
        <Text style={styles.text}>{locked ? t('myStats.lockedText') : t('myStats.cardText')}</Text>
        {locked && <Text style={styles.cta}>{t('myStats.unlock')}</Text>}
      </View>
      <Ionicons name={locked ? 'lock-closed' : 'chevron-forward'} size={18} color={colors.textLight} />
    </TouchableOpacity>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    card: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: spacing.md,
      backgroundColor: colors.card,
      borderRadius: radius.lg,
      padding: spacing.lg,
      borderWidth: 1,
      borderColor: colors.borderLight,
      marginTop: spacing.md,
    },
    locked: { borderColor: colors.gold, borderStyle: 'dashed' },
    icon: {
      width: 40,
      height: 40,
      borderRadius: 20,
      backgroundColor: colors.warningBg,
      alignItems: 'center',
      justifyContent: 'center',
    },
    title: { fontSize: 17, fontWeight: '700', color: colors.text },
    text: { color: colors.textSecondary, fontSize: 13, lineHeight: 18, marginTop: 2 },
    cta: { color: colors.gold, fontWeight: '700', marginTop: spacing.sm },
  });
}
