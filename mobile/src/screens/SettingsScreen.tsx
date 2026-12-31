import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { LANGUAGES, useTranslation } from '../i18n';
import { spacing, useTheme, type ThemePreference } from '../theme';
import { Card, SegmentedControl } from '../components/ui';
import { NotificationSettingsCard } from '../components/NotificationSettingsCard';
import { UsernameSettingsCard } from '../components/UsernameSettingsCard';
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
      <UsernameSettingsCard />

      <NotificationSettingsCard />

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
        <View style={styles.langGrid}>
          {LANGUAGES.map((lang) => {
            const selected = lang.code === locale;
            return (
              <TouchableOpacity
                key={lang.code}
                style={[styles.langItem, selected && styles.langItemSelected]}
                onPress={() => setLocale(lang.code)}
                accessibilityRole="radio"
                accessibilityState={{ selected }}
              >
                <Text style={[styles.langText, selected && styles.langTextSelected]} numberOfLines={1}>
                  {lang.name}
                </Text>
                {selected ? <Ionicons name="checkmark-circle" size={18} color={colors.primary} /> : null}
              </TouchableOpacity>
            );
          })}
        </View>
      </Card>

      <Card style={styles.card}>
        <TouchableOpacity style={styles.dangerRow} onPress={() => navigation.navigate('Support')}>
          <Ionicons name="mail-outline" size={20} color={colors.primary} />
          <Text style={styles.aboutText}>{t('settings.support')}</Text>
          <Ionicons name="chevron-forward" size={18} color={colors.textLight} />
        </TouchableOpacity>
        <Text style={styles.hint}>{t('settings.supportHint')}</Text>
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
    langGrid: { flexDirection: 'row', flexWrap: 'wrap', gap: spacing.sm },
    langItem: {
      flexBasis: '47%',
      flexGrow: 1,
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'space-between',
      gap: spacing.xs,
      paddingVertical: 10,
      paddingHorizontal: spacing.md,
      borderRadius: 12,
      borderWidth: 1,
      borderColor: colors.border,
      backgroundColor: colors.background,
    },
    langItemSelected: { borderColor: colors.primary, backgroundColor: colors.primarySoft },
    langText: { flexShrink: 1, color: colors.text, fontSize: 15, fontWeight: '600' },
    langTextSelected: { color: colors.primary, fontWeight: '700' },
    hint: {
      fontSize: 13,
      color: colors.textSecondary,
      marginBottom: spacing.md,
      lineHeight: 18,
    },
  });
}
