import { useState } from 'react';
import { ActivityIndicator, Alert, StyleSheet, Text, TouchableOpacity, View } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { useTranslation } from '../../i18n';
import { getGoogleIdToken, googleSignInAvailable } from '../../auth/googleSignIn';
import { exchangeGoogleToken, type GooglePendingSignup } from '../../auth/googleAuth';
import { authErrorMessage } from '../../utils/errors';
import { useTheme } from '../../theme';

export interface GoogleButtonProps {
  onSignedIn: () => void;
  onNeedsProfile: (pending: GooglePendingSignup) => void;
}

export { googleSignInAvailable };

/** "Google ile devam et" (Android; iOS once configured). Renders nothing when Google sign-in is not set up. */
export function GoogleButton({ onSignedIn, onNeedsProfile }: GoogleButtonProps) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const [busy, setBusy] = useState(false);
  if (!googleSignInAvailable) return null;

  const press = async () => {
    setBusy(true);
    try {
      const idToken = await getGoogleIdToken();
      if (!idToken) return;
      const result = await exchangeGoogleToken(idToken);
      if (result.signedIn) onSignedIn();
      else onNeedsProfile(result.pending);
    } catch (e) {
      Alert.alert(t('common.error'), authErrorMessage(e, t('google.error'), t));
    } finally {
      setBusy(false);
    }
  };

  return (
    <TouchableOpacity
      style={[styles.button, { borderColor: colors.border, backgroundColor: '#FFFFFF' }]}
      onPress={press}
      disabled={busy}
      accessibilityRole="button"
      activeOpacity={0.8}
    >
      {busy ? (
        <ActivityIndicator color="#1F1F1F" />
      ) : (
        <View style={styles.row}>
          <Ionicons name="logo-google" size={20} color="#4285F4" />
          <Text style={styles.label}>{t('google.continue')}</Text>
        </View>
      )}
    </TouchableOpacity>
  );
}

const styles = StyleSheet.create({
  button: {
    height: 52, borderRadius: 14, borderWidth: 1.5, alignItems: 'center', justifyContent: 'center',
    paddingHorizontal: 16, width: '100%',
  },
  row: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  label: { fontSize: 16, fontWeight: '700', color: '#1F1F1F' },
});
