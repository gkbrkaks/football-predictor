import { forwardRef, useMemo, useState } from 'react';
import { StyleSheet, TextInput, TouchableOpacity, View, type TextInputInstance, type TextInputProps } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTheme } from '../../theme';
import { useTranslation } from '../../i18n';

type Props = Omit<TextInputProps, 'style'> & {
  icon: keyof typeof Ionicons.glyphMap;
  /** Password field with a show / hide toggle. */
  password?: boolean;
};

/** Input with a leading icon, focus ring and (for passwords) a show / hide eye. */
export const AuthField = forwardRef<TextInputInstance, Props>(function AuthField({ icon, password, ...input }, ref) {
  const { colors } = useTheme();
  const { t } = useTranslation();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [focused, setFocused] = useState(false);
  const [hidden, setHidden] = useState(true);

  return (
    <View style={[styles.wrap, focused && styles.focused]}>
      <Ionicons name={icon} size={19} color={focused ? colors.primary : colors.textLight} />
      <TextInput
        ref={ref}
        {...input}
        secureTextEntry={password ? hidden : input.secureTextEntry}
        placeholderTextColor={colors.textLight}
        style={styles.input}
        onFocus={(e) => { setFocused(true); input.onFocus?.(e); }}
        onBlur={(e) => { setFocused(false); input.onBlur?.(e); }}
      />
      {password && (
        <TouchableOpacity
          onPress={() => setHidden((h) => !h)}
          hitSlop={10}
          accessibilityRole="button"
          accessibilityLabel={hidden ? t('auth.showPassword') : t('auth.hidePassword')}
        >
          <Ionicons name={hidden ? 'eye-outline' : 'eye-off-outline'} size={20} color={colors.textSecondary} />
        </TouchableOpacity>
      )}
    </View>
  );
});

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    wrap: {
      flexDirection: 'row', alignItems: 'center', gap: 10, height: 54, paddingHorizontal: 14,
      borderRadius: 14, borderWidth: 1.5, borderColor: colors.border, backgroundColor: colors.background,
      marginBottom: 12,
    },
    focused: { borderColor: colors.primary, backgroundColor: colors.card },
    input: { flex: 1, minWidth: 0, height: '100%', fontSize: 16, color: colors.text, outlineStyle: 'none' } as object,
  });
}
