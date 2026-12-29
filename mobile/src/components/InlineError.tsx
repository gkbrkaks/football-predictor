import { StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { radius, spacing, useTheme } from '../theme';

/** Error shown inside a form or sheet (an Alert would open behind a modal sheet). */
export function InlineError({ message }: { message?: string | null }) {
  const { colors } = useTheme();
  if (!message) return null;
  return (
    <View style={[styles.box, { backgroundColor: colors.danger + '14', borderColor: colors.danger + '55' }]}>
      <Ionicons name="alert-circle" size={18} color={colors.danger} />
      <Text style={[styles.text, { color: colors.danger }]}>{message}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: {
    flexDirection: 'row', alignItems: 'flex-start', gap: spacing.sm,
    borderWidth: 1, borderRadius: radius.md, padding: spacing.md, marginBottom: spacing.md,
  },
  text: { flex: 1, fontSize: 13.5, lineHeight: 19, fontWeight: '600' },
});
