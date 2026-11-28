import { ActivityIndicator, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { radius, useTheme } from '../../theme';

type Props = {
  label: string;
  odds?: number | null;
  previousOdds?: number | null;
  selected?: boolean;
  disabled?: boolean;
  pending?: boolean;
  onPress?: () => void;
  /** 'stack' = label above value (list), 'inline' = label left, value right (detail pairs). */
  layout?: 'stack' | 'inline';
};

/** The single odds button used everywhere: same size, states and movement arrow. */
export function OddsButton({
  label,
  odds,
  previousOdds,
  selected = false,
  disabled = false,
  pending = false,
  onPress,
  layout = 'stack',
}: Props) {
  const { colors } = useTheme();
  const has = odds != null;
  const movement =
    has && previousOdds != null && previousOdds !== odds ? (odds! > previousOdds ? 'up' : 'down') : null;
  const fg = selected ? colors.onSelection : colors.text;
  const sub = selected ? colors.onSelection : colors.textMuted;

  return (
    <TouchableOpacity
      activeOpacity={0.8}
      disabled={disabled || !has}
      onPress={onPress}
      style={[
        styles.base,
        layout === 'inline' ? styles.inline : styles.stack,
        {
          backgroundColor: selected ? colors.selection : colors.surface,
          borderColor: selected ? colors.selectionBorder : colors.border,
        },
        (!has && !pending) || disabled ? styles.dim : null,
      ]}
    >
      <Text style={[styles.label, { color: sub }]} numberOfLines={1}>
        {label}
      </Text>
      {pending && !has ? (
        <ActivityIndicator size="small" color={colors.textMuted} />
      ) : (
        <View style={styles.valueRow}>
          {movement && (
            <Text style={[styles.arrow, { color: movement === 'up' ? colors.success : colors.danger }]}>
              {movement === 'up' ? '▲' : '▼'}
            </Text>
          )}
          <Text style={[styles.value, { color: fg }]}>{has ? odds!.toFixed(2) : '–'}</Text>
        </View>
      )}
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  base: { borderWidth: 1, borderRadius: radius.md },
  stack: { flex: 1, minHeight: 48, alignItems: 'center', justifyContent: 'center', paddingVertical: 6, gap: 2 },
  inline: {
    flex: 1,
    minHeight: 46,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 14,
  },
  dim: { opacity: 0.45 },
  label: { fontSize: 11, fontWeight: '700', letterSpacing: 0.2 },
  valueRow: { flexDirection: 'row', alignItems: 'center', gap: 3 },
  arrow: { fontSize: 9 },
  value: { fontSize: 15, fontWeight: '800', fontVariant: ['tabular-nums'] },
});
