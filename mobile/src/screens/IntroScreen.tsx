import { useMemo, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation } from '../i18n';
import { radius, spacing, useTheme } from '../theme';
import { Button } from '../components/ui';
import { accountService } from '../services/accountService';

const ITEMS: { key: 1 | 2 | 3 | 4 | 5; icon: keyof typeof Ionicons.glyphMap }[] = [
  { key: 1, icon: 'ban-outline' },
  { key: 2, icon: 'wallet-outline' },
  { key: 3, icon: 'trophy-outline' },
  { key: 4, icon: 'star-outline' },
  { key: 5, icon: 'person-outline' },
];

/** One-time "no real money" info screen, shown until the user accepts it (stored on the server). */
export function IntroScreen({ onAccepted }: { onAccepted: () => void }) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [busy, setBusy] = useState(false);

  const accept = async () => {
    setBusy(true);
    // never block the user on a network error: the screen simply comes back next launch
    await accountService.acceptDisclaimer().catch(() => undefined);
    onAccepted();
  };

  return (
    <SafeAreaView style={styles.safe}>
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.hero}>
          <View style={styles.logo}>
            <Ionicons name="football" size={34} color={colors.textInverse} />
          </View>
          <Text style={styles.title}>{t('intro.title')}</Text>
          <Text style={styles.subtitle}>{t('intro.subtitle')}</Text>
        </View>
        {ITEMS.map(({ key, icon }) => (
          <View key={key} style={styles.item}>
            <View style={[styles.iconWrap, key === 1 && { backgroundColor: colors.danger }]}>
              <Ionicons name={icon} size={20} color={colors.textInverse} />
            </View>
            <View style={styles.itemBody}>
              <Text style={styles.itemTitle}>{t(`intro.item${key}Title`)}</Text>
              <Text style={styles.itemText}>{t(`intro.item${key}Text`)}</Text>
            </View>
          </View>
        ))}
      </ScrollView>
      <View style={styles.footer}>
        <Button title={t('intro.accept')} onPress={accept} loading={busy} size="lg" />
      </View>
    </SafeAreaView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    safe: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 560, alignSelf: 'center' },
    hero: { alignItems: 'center', paddingVertical: spacing.lg },
    logo: {
      width: 68, height: 68, borderRadius: 34, backgroundColor: colors.primary,
      alignItems: 'center', justifyContent: 'center', marginBottom: spacing.md,
    },
    title: { fontSize: 26, fontWeight: '800', color: colors.text },
    subtitle: { fontSize: 15, color: colors.textSecondary, marginTop: spacing.xs },
    item: {
      flexDirection: 'row', gap: spacing.md, padding: spacing.md, borderRadius: radius.lg,
      backgroundColor: colors.card, borderWidth: 1, borderColor: colors.borderLight,
    },
    iconWrap: {
      width: 38, height: 38, borderRadius: 19, backgroundColor: colors.primary,
      alignItems: 'center', justifyContent: 'center',
    },
    itemBody: { flex: 1 },
    itemTitle: { fontSize: 16, fontWeight: '700', color: colors.text, marginBottom: 2 },
    itemText: { fontSize: 14, color: colors.textSecondary, lineHeight: 20 },
    footer: {
      padding: spacing.lg, borderTopWidth: 1, borderTopColor: colors.borderLight,
      width: '100%', maxWidth: 560, alignSelf: 'center',
    },
  });
}
