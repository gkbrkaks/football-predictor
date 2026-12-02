import { useEffect, useMemo, useRef, useState } from 'react';
import { KeyboardAvoidingView, Platform, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View, type TextInputInstance } from 'react-native';
import { Button } from '../components/ui';
import { AuthHero } from '../components/auth/AuthHero';
import { AuthField } from '../components/auth/AuthField';
import { AuthMessage } from '../components/auth/AuthMessage';
import { useTranslation } from '../i18n';
import { authService } from '../services/authService';
import { spacing, useTheme } from '../theme';
import { extractError } from '../utils/errors';
import { createAuthStyles } from './LoginScreen';

const RESEND_SECONDS = 60;

interface Props {
  initialEmail?: string;
  onBack: () => void;
  /** Password changed: back to login with the e-mail filled in. */
  onDone: (email: string) => void;
}

/** Two steps: e-mail → 6-digit code + new password. */
export function ForgotPasswordScreen({ initialEmail, onBack, onDone }: Props) {
  const { t } = useTranslation();
  const { colors } = useTheme();
  const styles = useMemo(() => ({ ...createAuthStyles(colors), ...createStyles(colors) }), [colors]);
  const [step, setStep] = useState<'email' | 'code'>('email');
  const [email, setEmail] = useState(initialEmail ?? '');
  const [code, setCode] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const passwordRef = useRef<TextInputInstance>(null);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(timer);
  }, [cooldown]);

  const sendCode = async () => {
    if (!/^\S+@\S+\.\S+$/.test(email.trim())) {
      setError(t('auth.fillAll'));
      return;
    }
    setError('');
    setLoading(true);
    try {
      await authService.forgotPassword(email.trim());
      setStep('code');
      setCooldown(RESEND_SECONDS);
    } catch (e) {
      setError(extractError(e));
    } finally {
      setLoading(false);
    }
  };

  const reset = async () => {
    if (code.length !== 6 || password.length < 6) {
      setError(t('auth.fillAll'));
      return;
    }
    setError('');
    setLoading(true);
    try {
      await authService.resetPassword(email.trim(), code, password);
      onDone(email.trim());
    } catch (e) {
      const errCode = (e as { response?: { data?: { code?: string } } }).response?.data?.code;
      setError(errCode === 'INVALID_RESET_CODE' ? t('forgot.invalidCode') : extractError(e));
    } finally {
      setLoading(false);
    }
  };

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView style={styles.flex} contentContainerStyle={styles.scroll} keyboardShouldPersistTaps="handled">
        <AuthHero
          compact
          icon="key"
          title={t('forgot.title')}
          subtitle={t('forgot.subtitle')}
          onBack={onBack}
          backLabel={t('forgot.back')}
        />

        <View style={styles.card}>
          {step === 'email' ? (
            <>
              <Text style={styles.stepText}>{t('forgot.emailStep')}</Text>
              <AuthField
                icon="mail-outline"
                placeholder={t('auth.email')}
                value={email}
                onChangeText={setEmail}
                autoCapitalize="none"
                autoComplete="email"
                keyboardType="email-address"
                returnKeyType="send"
                onSubmitEditing={sendCode}
              />
              {error ? <AuthMessage text={error} /> : null}
              <Button title={t('forgot.send')} onPress={sendCode} loading={loading} size="lg" />
            </>
          ) : (
            <>
              <AuthMessage kind="success" text={t('forgot.codeSent', { email: email.trim() })} />
              <TextInput
                value={code}
                onChangeText={(v) => setCode(v.replace(/\D/g, '').slice(0, 6))}
                placeholder="••••••"
                placeholderTextColor={colors.textLight}
                keyboardType="number-pad"
                textContentType="oneTimeCode"
                autoComplete="one-time-code"
                maxLength={6}
                accessibilityLabel={t('forgot.code')}
                style={styles.code}
                returnKeyType="next"
                onSubmitEditing={() => passwordRef.current?.focus()}
              />
              <AuthField
                ref={passwordRef}
                icon="lock-closed-outline"
                password
                placeholder={t('forgot.newPassword')}
                value={password}
                onChangeText={setPassword}
                autoComplete="new-password"
                textContentType="newPassword"
                returnKeyType="go"
                onSubmitEditing={reset}
              />
              {error ? <AuthMessage text={error} /> : null}
              <Button title={t('forgot.reset')} onPress={reset} loading={loading} size="lg" />

              <View style={styles.actions}>
                <TouchableOpacity onPress={sendCode} disabled={cooldown > 0 || loading} hitSlop={8}>
                  <Text style={[styles.link, cooldown > 0 && styles.disabled]}>
                    {cooldown > 0 ? t('forgot.resendIn', { seconds: cooldown }) : t('forgot.resend')}
                  </Text>
                </TouchableOpacity>
                <TouchableOpacity onPress={() => { setStep('email'); setCode(''); setError(''); }} hitSlop={8}>
                  <Text style={styles.link}>{t('forgot.changeEmail')}</Text>
                </TouchableOpacity>
              </View>
            </>
          )}
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

function createStyles(colors: ReturnType<typeof useTheme>['colors']) {
  return StyleSheet.create({
    stepText: { fontSize: 15, color: colors.textSecondary, marginBottom: spacing.md, lineHeight: 21 },
    code: {
      height: 64, borderRadius: 14, borderWidth: 1.5, borderColor: colors.border, backgroundColor: colors.background,
      textAlign: 'center', fontSize: 30, fontWeight: '800', letterSpacing: 12, color: colors.text, marginBottom: 12,
    },
    actions: { alignItems: 'center', marginTop: spacing.lg, gap: spacing.md },
    disabled: { color: colors.textLight },
  });
}
