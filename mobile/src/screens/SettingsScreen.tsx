import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTranslation, type Locale } from '../i18n';
import { spacing, useTheme, type ThemePreference } from '../theme';
import { Card, SegmentedControl } from '../components/ui';
import { MembershipCard } from '../components/MembershipCard';
import { NotificationSettingsCard } from '../components/NotificationSettingsCard';
import { PrivacySettingsCard } from '../components/PrivacySettingsCard';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import type { RootStackParamList } from '../navigation/types';

export function SettingsScreen() {
  const { colors } = useTheme();
  const { t, locale, setLocale } = useTranslation();
  const { preference, setPreference } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const navigation = useNavigation<NativeStackNavigationProp<RootStackParamList>>();

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <MembershipCard onOpenPremium={() => navigation.navigate('Premium')} />

      <NotificationSettingsCard />

      <PrivacySettingsCard />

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

      <Card style={styles.card}>
        <TouchableOpacity style={styles.dangerRow} onPress={() => navigation.navigate('About')}>
          <Ionicons name="information-circle-outline" size={20} color={colors.primary} />
          <Text style={styles.aboutText}>{t('settings.about')}</Text>
          <Ionicons name="chevron-forward" size={18} color={colors.textLight} />
        </TouchableOpacity>
        <Text style={styles.hint}>{t('settings.aboutHint')}</Text>
      </Card>

      <Card style={styles.card}>
        <Text style={styles.sectionTitle}>{t('settings.account')}</Text>
        <TouchableOpacity style={styles.dangerRow} onPress={() => navigation.navigate('DeleteAccount')}>
          <Ionicons name="trash-outline" size={20} color={colors.danger} />
          <Text style={styles.dangerText}>{t('settings.deleteAccount')}</Text>
          <Ionicons name="chevron-forward" size={18} color={colors.textLight} />
        </TouchableOpacity>
        <Text style={styles.hint}>{t('settings.deleteAccountHint')}</Text>
      </Card>
    </ScrollView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    container: { flex: 1, backgroundColor: colors.background },
    content: { padding: spacing.lg, gap: spacing.md, width: '100%', maxWidth: 760, alignSelf: 'center' },
    card: { marginBottom: 0 },
    sectionTitle: {
      fontSize: 17,
      fontWeight: '700',
      color: colors.text,
      marginBottom: spacing.xs,
    },
    dangerRow: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, paddingVertical: spacing.sm },
    aboutText: { flex: 1, color: colors.text, fontWeight: '700', fontSize: 15 },
    dangerText: { flex: 1, color: colors.danger, fontWeight: '700', fontSize: 15 },
    hint: {
      fontSize: 13,
      color: colors.textSecondary,
      marginBottom: spacing.md,
      lineHeight: 18,
    },
  });
}
