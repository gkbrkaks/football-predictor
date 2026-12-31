import { Modal, Pressable, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../ui';
import { GoogleButton, googleSignInAvailable } from './GoogleButton';
import type { AccountReason } from '../../auth/GuestContext';
import type { GooglePendingSignup } from '../../auth/googleAuth';
import { useTranslation } from '../../i18n';
import { spacing, useTheme } from '../../theme';

const ICONS: Record<AccountReason, keyof typeof Ionicons.glyphMap> = {
  pick: 'receipt', coupon: 'receipt', league: 'trophy', social: 'people', profile: 'person', generic: 'football',
};

/** Bottom sheet shown when a guest tries to do something: Google, e-mail sign-up, or sign in. */
export function AccountSheet({
  reason,
  onClose,
  onSignedIn,
  onGooglePending,
  onRegister,
  onLogin,
}: {
  reason: AccountReason | null;
  onClose: () => void;
  onSignedIn: () => void;
  onGooglePending: (pending: GooglePendingSignup) => void;
  onRegister: () => void;
  onLogin: () => void;
}) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const insets = useSafeAreaInsets();
  const r = reason ?? 'generic';

  return (
    <Modal visible={reason != null} transparent animationType="slide" onRequestClose={onClose}>
      <Pressable style={styles.backdrop} onPress={onClose} accessibilityLabel={t('common.close')} />
      <View style={[styles.sheet, { backgroundColor: colors.card, paddingBottom: insets.bottom + spacing.lg }]}>
        <View style={[styles.handle, { backgroundColor: colors.border }]} />
        <TouchableOpacity style={styles.close} onPress={onClose} hitSlop={12} accessibilityLabel={t('common.close')}>
          <Ionicons name="close" size={24} color={colors.textSecondary} />
        </TouchableOpacity>
        <View style={[styles.icon, { backgroundColor: colors.primaryMuted }]}>
          <Ionicons name={ICONS[r]} size={28} color={colors.primary} />
        </View>
        <Text style={[styles.title, { color: colors.text }]}>{t(`guest.sheet.${r}`)}</Text>
        <Text style={[styles.subtitle, { color: colors.textSecondary }]}>{t('guest.sheet.subtitle')}</Text>
        <View style={styles.actions}>
          <GoogleButton onSignedIn={onSignedIn} onNeedsProfile={onGooglePending} />
          <Button
            title={t('guest.registerEmail')}
            onPress={onRegister}
            variant={googleSignInAvailable ? 'outline' : 'primary'}
            size="lg"
          />
          <TouchableOpacity onPress={onLogin} hitSlop={8} style={styles.loginRow}>
            <Text style={{ color: colors.textSecondary, fontSize: 14 }}>{t('auth.haveAccount')} </Text>
            <Text style={{ color: colors.primary, fontSize: 14, fontWeight: '700' }}>{t('auth.signIn')}</Text>
          </TouchableOpacity>
        </View>
      </View>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: { flex: 1, backgroundColor: 'rgba(0,0,0,0.45)' },
  sheet: {
    borderTopLeftRadius: 24, borderTopRightRadius: 24, paddingHorizontal: spacing.xl, paddingTop: spacing.sm,
    alignItems: 'center', width: '100%', maxWidth: 560, alignSelf: 'center',
  },
  handle: { width: 40, height: 4, borderRadius: 2, marginBottom: spacing.md },
  close: { position: 'absolute', right: spacing.lg, top: spacing.md },
  icon: { width: 56, height: 56, borderRadius: 28, alignItems: 'center', justifyContent: 'center', marginBottom: spacing.md },
  title: { fontSize: 20, fontWeight: '800', textAlign: 'center' },
  subtitle: { fontSize: 14, textAlign: 'center', marginTop: 6, marginBottom: spacing.lg },
  actions: { width: '100%', gap: spacing.md },
  loginRow: { flexDirection: 'row', justifyContent: 'center', paddingVertical: spacing.sm },
});
