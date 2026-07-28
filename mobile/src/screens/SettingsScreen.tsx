import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text } from 'react-native';
import { useTranslation, type Locale } from '../i18n';
import { spacing, useTheme, type ThemePreference } from '../theme';
import { Card, SegmentedControl } from '../components/ui';

export function SettingsScreen() {
  const { colors } = useTheme();
  const { t, locale, setLocale } = useTranslation();
  const { preference, setPreference } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Card style={styles.card}>
        <Text style={styles.sectionTitle}>{t('settings.appearance')}</Text>
        <Text style={styles.hint}>{t('settings.appearanceHint')}</Text>
        <SegmentedControl<ThemePreference>
          options={[
            { key: 'system', label: t('settings.themeSystem') },
            { key: 'light', label: t('settings.themeLight') },
            { key: 'dark', label: t('settings.themeDark') },
          ]}
          value={preference}
          onChange={setPreference}
        />
      </Card>

      <Card style={styles.card}>
        <Text style={styles.sectionTitle}>{t('settings.language')}</Text>
        <Text style={styles.hint}>{t('settings.languageHint')}</Text>
        <SegmentedControl<Locale>
          options={[
            { key: 'tr', label: t('settings.languageTr') },
            { key: 'en', label: t('settings.languageEn') },
          ]}
          value={locale}
          onChange={setLocale}
        />
      </Card>
    </ScrollView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, gap: spacing.md },
    card: { marginBottom: 0 },
    sectionTitle: {
      fontSize: 17,
      fontWeight: '700',
      color: colors.text,
      marginBottom: spacing.xs,
    },
    hint: {
      fontSize: 13,
      color: colors.textSecondary,
      marginBottom: spacing.md,
      lineHeight: 18,
    },
  });
}
