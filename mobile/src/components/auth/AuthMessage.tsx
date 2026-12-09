import { StyleSheet, Text, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTheme } from '../../theme';

/** Inline error / success box of the auth forms. */
export function AuthMessage({ text, kind = 'error' }: { text: string; kind?: 'error' | 'success' }) {
  const { colors } = useTheme();
  const color = kind === 'error' ? colors.danger : colors.success;
  return (
    <View style={[styles.box, { borderColor: color, backgroundColor: kind === 'error' ? colors.dangerSoft : colors.successBg }]}>
      <Ionicons name={kind === 'error' ? 'alert-circle' : 'checkmark-circle'} size={18} color={color} />
      <Text style={[styles.text, { color }]}>{text}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  box: { flexDirection: 'row', alignItems: 'flex-start', gap: 8, padding: 12, borderRadius: 12, borderWidth: 1, marginBottom: 12 },
  text: { flex: 1, fontSize: 14, fontWeight: '600', lineHeight: 19 },
});
