import { ActivityIndicator, Modal, StyleSheet, Text, TextInput, TouchableOpacity, View, ViewStyle, KeyboardAvoidingView } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTheme } from '../../theme';
import { radius, shadows, spacing } from '../../theme';

export { TeamAvatar } from './TeamAvatar';
export { ResponsiveContainer } from './Responsive';
export { OddsButton } from './OddsButton';
export { SearchField } from './SearchField';

export function LoadingScreen() {
  const { colors } = useTheme();
  return (
    <View style={[styles.loading, { backgroundColor: colors.background }]}>
      <ActivityIndicator size="large" color={colors.primary} />
    </View>
  );
}

export function Screen({ children, style, edges }: {
  children?: React.ReactNode;
  style?: ViewStyle;
  edges?: ('top' | 'bottom' | 'left' | 'right')[];
}) {
  const { colors } = useTheme();
  return (
    <SafeAreaView style={[styles.screen, { backgroundColor: colors.background }, style]} edges={edges ?? ['left', 'right']}>
      {children}
    </SafeAreaView>
  );
}

type ButtonVariant = 'primary' | 'secondary' | 'outline' | 'ghost' | 'danger';

export function Button({
  title, onPress, variant = 'primary', disabled, loading, style, fullWidth = true, size = 'md',
}: {
  title: string; onPress: () => void; variant?: ButtonVariant; disabled?: boolean;
  loading?: boolean; style?: ViewStyle; fullWidth?: boolean; size?: 'sm' | 'md' | 'lg';
}) {
  const { colors } = useTheme();
  const isDisabled = disabled || loading;
  const variantStyle = {
    primary: { backgroundColor: colors.primary },
    secondary: { backgroundColor: colors.primaryMuted },
    outline: { backgroundColor: 'transparent', borderWidth: 1.5, borderColor: colors.border },
    ghost: { backgroundColor: 'transparent' },
    danger: { backgroundColor: colors.danger },
  }[variant];
  const textStyle = {
    primary: { color: colors.textInverse },
    secondary: { color: colors.primary },
    outline: { color: colors.primary },
    ghost: { color: colors.primary },
    danger: { color: colors.textInverse },
  }[variant];

  return (
    <TouchableOpacity
      style={[styles.btnBase, btnSizes[size], variantStyle, fullWidth && styles.fullWidth, isDisabled && styles.disabled, style]}
      onPress={onPress} disabled={isDisabled} activeOpacity={0.8}
    >
      <Text style={[styles.btnText, textStyle, size === 'sm' && styles.btnTextSm]}>
        {loading ? '...' : title}
      </Text>
    </TouchableOpacity>
  );
}

export function Card({ children, style, onPress, accentColor }: {
  children: React.ReactNode; style?: ViewStyle; onPress?: () => void; accentColor?: string;
}) {
  const { colors } = useTheme();
  const inner = (
    <View style={[
      styles.card,
      {
        backgroundColor: colors.card,
        borderColor: colors.borderLight,
      },
      accentColor && { borderLeftColor: accentColor, borderLeftWidth: 4 },
      style,
    ]}>
      {children}
    </View>
  );
  return onPress ? <TouchableOpacity onPress={onPress} activeOpacity={0.85}>{inner}</TouchableOpacity> : inner;
}

export function Input({ style, ...props }: {
  value: string; onChangeText: (t: string) => void; placeholder?: string;
  secureTextEntry?: boolean; autoCapitalize?: 'none' | 'sentences' | 'words' | 'characters';
  keyboardType?: 'default' | 'number-pad' | 'email-address'; style?: ViewStyle;
}) {
  const { colors } = useTheme();
  return (
    <TextInput
      placeholderTextColor={colors.textLight}
      {...props}
      // the caller's style is added on top; it must not replace the border / background / padding
      style={[styles.input, {
        backgroundColor: colors.surface,
        borderColor: colors.border,
        color: colors.text,
      }, style]}
    />
  );
}

export function Badge({ label, variant = 'default' }: { label: string; variant?: 'default' | 'success' | 'danger' | 'warning' | 'accent' }) {
  const { colors } = useTheme();
  const bg = {
    default: colors.primaryMuted,
    success: colors.successBg,
    danger: colors.dangerSoft,
    warning: colors.warningBg,
    accent: colors.accentSoft,
  }[variant];
  const fg = {
    default: colors.primary,
    success: colors.success,
    danger: colors.danger,
    warning: colors.warning,
    accent: colors.accent,
  }[variant];

  return (
    <View style={[styles.badge, { backgroundColor: bg }]}>
      <Text style={[styles.badgeText, { color: fg }]}>{label}</Text>
    </View>
  );
}

export function Avatar({ name, size = 48, color }: { name: string; size?: number; color?: string }) {
  const { colors } = useTheme();
  const bg = color ?? colors.primary;
  return (
    <View style={[styles.avatar, { width: size, height: size, borderRadius: size / 2, backgroundColor: bg }]}>
      <Text style={[styles.avatarText, { fontSize: size * 0.4, color: colors.textInverse }]}>{name.charAt(0).toUpperCase()}</Text>
    </View>
  );
}

export function SectionHeader({ title, action }: { title: string; action?: { label: string; onPress: () => void } }) {
  const { colors } = useTheme();
  return (
    <View style={styles.sectionRow}>
      <Text style={[styles.sectionTitle, { color: colors.text }]}>{title}</Text>
      {action && (
        <TouchableOpacity onPress={action.onPress}>
          <Text style={[styles.sectionAction, { color: colors.primary }]}>{action.label}</Text>
        </TouchableOpacity>
      )}
    </View>
  );
}

export function EmptyState({ title, subtitle }: { title: string; subtitle?: string }) {
  const { colors } = useTheme();
  return (
    <View style={styles.empty}>
      <Text style={[styles.emptyTitle, { color: colors.textSecondary }]}>{title}</Text>
      {subtitle ? <Text style={[styles.emptySubtitle, { color: colors.textLight }]}>{subtitle}</Text> : null}
    </View>
  );
}

export function SegmentedControl<T extends string>({ options, value, onChange }: {
  options: { key: T; label: string }[]; value: T; onChange: (key: T) => void;
}) {
  const { colors: c } = useTheme();
  return (
    <View style={[styles.segRow, { backgroundColor: c.borderLight }]}>
      {options.map((opt) => {
        const active = opt.key === value;
        return (
          <TouchableOpacity
            key={opt.key}
            style={[styles.segItem, active && [styles.segItemActive, { backgroundColor: c.surface }]]}
            onPress={() => onChange(opt.key)}
          >
            <Text style={[styles.segLabel, { color: c.textSecondary }, active && { color: c.primary }]}>
              {opt.label}
            </Text>
          </TouchableOpacity>
        );
      })}
    </View>
  );
}

export function ModalSheet({ visible, title, onClose, children }: {
  visible: boolean; title: string; onClose: () => void; children: React.ReactNode;
}) {
  const { colors } = useTheme();
  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={onClose} statusBarTranslucent>
      {/* The sheet sits at the bottom: without this the keyboard opens on top of its inputs and buttons. */}
      <KeyboardAvoidingView style={styles.modalOverlay} behavior="padding">
        <TouchableOpacity style={[styles.modalBackdrop, { backgroundColor: colors.overlay }]} onPress={onClose} activeOpacity={1} />
        <View style={[styles.modalSheet, { backgroundColor: colors.surface }]}>
          <View style={[styles.modalHandle, { backgroundColor: colors.border }]} />
          <Text style={[styles.modalTitle, { color: colors.text }]}>{title}</Text>
          {children}
        </View>
      </KeyboardAvoidingView>
    </Modal>
  );
}

export function IconButton({ name, onPress, badge, size = 24, color }: {
  name: keyof typeof Ionicons.glyphMap; onPress: () => void; badge?: number; size?: number; color?: string;
}) {
  const { colors: c } = useTheme();
  const iconColor = color ?? c.primary;
  return (
    <TouchableOpacity style={styles.iconBtn} onPress={onPress} hitSlop={8}>
      <Ionicons name={name} size={size} color={iconColor} />
      {badge != null && badge > 0 && (
        <View style={[styles.iconBadge, { backgroundColor: c.danger }]}>
          <Text style={[styles.iconBadgeText, { color: c.textInverse }]}>{badge > 99 ? '99+' : badge}</Text>
        </View>
      )}
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1 },
  loading: { flex: 1, justifyContent: 'center', alignItems: 'center' },
  btnBase: { borderRadius: radius.md, alignItems: 'center', justifyContent: 'center' },
  fullWidth: { width: '100%' },
  disabled: { opacity: 0.5 },
  btnText: { fontSize: 15, fontWeight: '700' },
  btnTextSm: { fontSize: 13 },
  card: {
    borderRadius: radius.lg, padding: spacing.lg,
    marginBottom: spacing.md, borderWidth: 1, ...shadows.sm,
  },
  input: {
    borderWidth: 1,
    borderRadius: radius.md, paddingHorizontal: spacing.lg, paddingVertical: 14,
    fontSize: 15, marginBottom: spacing.md,
  },
  badge: { paddingHorizontal: 10, paddingVertical: 4, borderRadius: radius.full, alignSelf: 'flex-start' },
  badgeText: { fontSize: 12, fontWeight: '700' },
  avatar: { alignItems: 'center', justifyContent: 'center' },
  avatarText: { fontWeight: '700' },
  sectionRow: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginBottom: spacing.md, marginTop: spacing.lg },
  sectionTitle: { fontSize: 17, fontWeight: '700' },
  sectionAction: { fontSize: 14, fontWeight: '600' },
  empty: { alignItems: 'center', paddingVertical: spacing.xxxl, paddingHorizontal: spacing.xxl },
  emptyTitle: { fontSize: 16, fontWeight: '600', textAlign: 'center' },
  emptySubtitle: { fontSize: 14, textAlign: 'center', marginTop: spacing.sm, lineHeight: 20 },
  segRow: { flexDirection: 'row', borderRadius: radius.md, padding: 4, gap: 4 },
  segItem: { flex: 1, paddingVertical: 10, borderRadius: radius.sm, alignItems: 'center' },
  segItemActive: { ...shadows.sm },
  segLabel: { fontSize: 13, fontWeight: '600' },
  modalOverlay: { flex: 1, justifyContent: 'flex-end' },
  modalBackdrop: { ...StyleSheet.absoluteFill },
  modalSheet: { borderTopLeftRadius: radius.xl, borderTopRightRadius: radius.xl, padding: spacing.xxl, paddingBottom: spacing.xxxl },
  modalHandle: { width: 40, height: 4, borderRadius: 2, alignSelf: 'center', marginBottom: spacing.lg },
  modalTitle: { fontSize: 20, fontWeight: '700', marginBottom: spacing.lg },
  iconBtn: { padding: spacing.sm, position: 'relative' },
  iconBadge: { position: 'absolute', top: 2, right: 2, borderRadius: 10, minWidth: 18, height: 18, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 4 },
  iconBadgeText: { fontSize: 10, fontWeight: '700' },
});

const btnSizes = StyleSheet.create({ sm: { paddingVertical: 8, paddingHorizontal: 14 }, md: { paddingVertical: 14, paddingHorizontal: 20 }, lg: { paddingVertical: 16, paddingHorizontal: 24 } });
