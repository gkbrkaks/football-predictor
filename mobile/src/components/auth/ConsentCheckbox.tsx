import { Linking, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { PRIVACY_URL, TERMS_URL } from '../../config';
import { useTranslation } from '../../i18n';
import { spacing, useTheme } from '../../theme';

/** "I am 18 or older and accept the Terms of Use and the Privacy Policy" with tappable links. */
export function ConsentCheckbox({ checked, onChange }: { checked: boolean; onChange: (v: boolean) => void }) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  // "{{terms}}" and "{{privacy}}" in the sentence become links; the word order differs per language
  const parts = t('auth.ageConfirm').split(/(\{\{terms\}\}|\{\{privacy\}\})/).filter(Boolean);
  const label = t('auth.ageConfirm', { terms: t('auth.ageTermsLink'), privacy: t('auth.agePrivacyLink') });
  const toggle = () => onChange(!checked);
  const link = { color: colors.primary, fontWeight: '700' as const, textDecorationLine: 'underline' as const };

  return (
    <View style={styles.row}>
      <TouchableOpacity
        onPress={toggle}
        accessibilityRole="checkbox"
        accessibilityState={{ checked }}
        accessibilityLabel={label}
        hitSlop={8}
      >
        <Ionicons name={checked ? 'checkbox' : 'square-outline'} size={22} color={checked ? colors.primary : colors.textSecondary} />
      </TouchableOpacity>
      <Text style={[styles.text, { color: colors.text }]} onPress={toggle}>
        {parts.map((part, i) =>
          part === '{{terms}}' ? (
            <Text key={i} style={link} onPress={() => Linking.openURL(TERMS_URL)} accessibilityRole="link">
              {t('auth.ageTermsLink')}
            </Text>
          ) : part === '{{privacy}}' ? (
            <Text key={i} style={link} onPress={() => Linking.openURL(PRIVACY_URL)} accessibilityRole="link">
              {t('auth.agePrivacyLink')}
            </Text>
          ) : (
            part
          ),
        )}
      </Text>
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm, marginTop: 2, marginBottom: spacing.md },
  text: { flex: 1, fontSize: 14, lineHeight: 20, fontWeight: '600' },
});
