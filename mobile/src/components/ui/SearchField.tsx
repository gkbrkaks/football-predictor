import { useMemo, useState } from 'react';
import { StyleSheet, TextInput, TouchableOpacity, View, type ViewStyle } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { radius, useTheme } from '../../theme';

/** A search box that clearly looks like one: magnifier, frame, focus ring and a clear button. */
export function SearchField({ value, onChangeText, placeholder, onSubmit, autoCapitalize = 'none', style }: {
  value: string;
  onChangeText: (text: string) => void;
  placeholder?: string;
  /** Keyboard "search" key. */
  onSubmit?: () => void;
  autoCapitalize?: 'none' | 'characters' | 'words' | 'sentences';
  style?: ViewStyle;
}) {
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [focused, setFocused] = useState(false);

  return (
    <View style={[styles.wrap, focused && styles.focused, style]}>
      <Ionicons name="search" size={19} color={focused ? colors.primary : colors.textSecondary} />
      <TextInput
        value={value}
        onChangeText={onChangeText}
        placeholder={placeholder}
        placeholderTextColor={colors.textLight}
        autoCapitalize={autoCapitalize}
        autoCorrect={false}
        returnKeyType="search"
        onSubmitEditing={onSubmit}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        style={styles.input}
        accessibilityRole="search"
      />
      {value.length > 0 && (
        <TouchableOpacity onPress={() => onChangeText('')} hitSlop={10} accessibilityLabel="clear">
          <Ionicons name="close-circle" size={18} color={colors.textLight} />
        </TouchableOpacity>
      )}
    </View>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    wrap: {
      flexDirection: 'row', alignItems: 'center', gap: 10, height: 50, paddingHorizontal: 14,
      borderRadius: radius.md, borderWidth: 1.5, borderColor: colors.border, backgroundColor: colors.card,
    },
    focused: { borderColor: colors.primary },
    input: { flex: 1, minWidth: 0, height: '100%', fontSize: 15.5, color: colors.text, outlineStyle: 'none' } as object,
  });
}
