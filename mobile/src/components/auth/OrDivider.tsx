import { StyleSheet, Text, View } from 'react-native';
import { useTranslation } from '../../i18n';
import { spacing, useTheme } from '../../theme';

/** "──── veya ────" between the Google button and the e-mail form. */
export function OrDivider() {
  const { t } = useTranslation();
  const { colors } = useTheme();
  return (
    <View style={styles.row}>
      <View style={[styles.line, { backgroundColor: colors.borderLight }]} />
      <Text style={[styles.text, { color: colors.textSecondary }]}>{t('google.or')}</Text>
      <View style={[styles.line, { backgroundColor: colors.borderLight }]} />
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: spacing.sm, marginVertical: spacing.md },
  line: { flex: 1, height: 1 },
  text: { fontSize: 13, fontWeight: '600' },
});
