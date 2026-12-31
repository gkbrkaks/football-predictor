import { useMemo, useRef, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View, type TextInputInstance } from 'react-native';
import Ionicons from '@expo/vector-icons/Ionicons';
import { Button } from '../components/ui';
import { AuthHero } from '../components/auth/AuthHero';
import { AuthField } from '../components/auth/AuthField';
import { AuthMessage } from '../components/auth/AuthMessage';
import { GoogleButton, googleSignInAvailable } from '../components/auth/GoogleButton';
import { OrDivider } from '../components/auth/OrDivider';
import type { GooglePendingSignup } from '../auth/googleAuth';
import { useTranslation } from '../i18n';
import { authService } from '../services/authService';
import { setSessionToken } from '../services/session';
import { authErrorMessage } from '../utils/errors';
import { spacing, useTheme } from '../theme';

interface Props {
  onSuccess: () => void;
  onRegister: () => void;
  onForgot?: (email: string) => void;
  initialEmail?: string;
  notice?: string;
  /** Shown as a modal over the guest app: back closes it. */
  onClose?: () => void;
  /** Google sign-in with a new e-mail: finish the account (username + terms). */
  onGooglePending?: (pending: GooglePendingSignup) => void;
}

export function LoginScreen({ onSuccess, onRegister, onForgot, initialEmail, notice, onClose, onGooglePending }: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => createStyles(colors), [colors]);
  const [email, setEmail] = useState(initialEmail ?? '');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const passwordRef = useRef<TextInputInstance>(null);

  const login = async () => {
    if (!email.trim() || !password) {
      setError(t('auth.fillAll'));
      return;
    }
    setError('');
    setLoading(true);
    try {
      const { data } = await authService.login(email.trim(), password);
      await setSessionToken(data.token);
      onSuccess();
    } catch (e) {
      setError(authErrorMessage(e, t('auth.loginError'), t));
    } finally {
      setLoading(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView style={styles.flex} contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
        <AuthHero
          title={t('auth.brand')}
          subtitle={t('auth.tagline')}
          onBack={onClose}
          backLabel={onClose ? t('common.back') : undefined}
          chips={[
            { icon: 'football', label: t('auth.chipPredict') },
            { icon: 'trophy', label: t('auth.chipLeagues') },
            { icon: 'shield-checkmark', label: t('auth.chipNoMoney') },
          ]}
        />

        <View style={styles.card}>
          <Text style={styles.title}>{t('auth.welcomeBack')}</Text>
          <Text style={styles.subtitle}>{t('auth.loginSubtitle')}</Text>

          {notice ? <AuthMessage kind="success" text={notice} /> : null}
          {onGooglePending && googleSignInAvailable && (
            <>
              <GoogleButton onSignedIn={onSuccess} onNeedsProfile={onGooglePending} />
              <OrDivider />
            </>
          )}
          <AuthField
            icon="mail-outline"
            placeholder={t('auth.email')}
            value={email}
            onChangeText={setEmail}
            autoCapitalize="none"
            autoComplete="email"
            keyboardType="email-address"
            textContentType="emailAddress"
            returnKeyType="next"
            onSubmitEditing={() => passwordRef.current?.focus()}
          />
          <AuthField
            ref={passwordRef}
            icon="lock-closed-outline"
            password
            placeholder={t('auth.password')}
            value={password}
            onChangeText={setPassword}
            autoComplete="password"
            textContentType="password"
            returnKeyType="go"
            onSubmitEditing={login}
          />

          {onForgot && (
            <TouchableOpacity style={styles.forgot} onPress={() => onForgot(email.trim())} hitSlop={8}>
              <Text style={styles.link}>{t('auth.forgot')}</Text>
            </TouchableOpacity>
          )}

          {error ? <AuthMessage text={error} /> : null}
          <Button title={t('auth.login')} onPress={login} loading={loading} size="lg" />

          <View style={styles.switchRow}>
            <Text style={styles.muted}>{t('auth.noAccount')}</Text>
            <TouchableOpacity onPress={onRegister} hitSlop={8}>
              <Text style={styles.link}>{t('auth.signUp')}</Text>
            </TouchableOpacity>
          </View>
        </View>

        <View style={styles.footer}>
          <Ionicons name="shield-checkmark-outline" size={14} color={colors.textLight} />
          <Text style={styles.footerText}>{t('auth.footer')}</Text>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

export function createAuthStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    flex: { flex: 1, backgroundColor: colors.background },
    scroll: { flexGrow: 1, width: '100%', maxWidth: 520, alignSelf: 'center', paddingBottom: spacing.xxl },
    card: {
      marginHorizontal: spacing.lg,
      marginTop: -spacing.xxxl - spacing.lg,
      padding: spacing.xl,
      backgroundColor: colors.card,
      borderRadius: 24,
      borderWidth: 1,
      borderColor: colors.borderLight,
      shadowColor: '#0D1F17',
      shadowOffset: { width: 0, height: 12 },
      shadowOpacity: 0.1,
      shadowRadius: 28,
      elevation: 6,
    },
    title: { fontSize: 22, fontWeight: '800', color: colors.text, letterSpacing: -0.3 },
    subtitle: { fontSize: 14, color: colors.textSecondary, marginTop: 4, marginBottom: spacing.lg, lineHeight: 20 },
    forgot: { alignSelf: 'flex-end', marginTop: -2, marginBottom: spacing.md },
    link: { color: colors.primaryLight, fontWeight: '700', fontSize: 14 },
    muted: { color: colors.textSecondary, fontSize: 14 },
    switchRow: { flexDirection: 'row', justifyContent: 'center', alignItems: 'center', gap: 6, marginTop: spacing.lg },
    footer: { flexDirection: 'row', justifyContent: 'center', alignItems: 'center', gap: 6, marginTop: spacing.xl },
    footerText: { color: colors.textLight, fontSize: 12, fontWeight: '600' },
  });
}

const createStyles = createAuthStyles;
